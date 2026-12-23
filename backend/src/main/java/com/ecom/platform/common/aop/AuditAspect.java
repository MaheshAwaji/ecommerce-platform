package com.ecom.platform.common.aop;

import com.ecom.platform.common.entity.AuditLog;
import com.ecom.platform.common.repository.AuditLogRepository;
import lombok.RequiredArgsConstructor;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.AfterReturning;
import org.aspectj.lang.annotation.Aspect;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.Arrays;

/**
 * WHY @AfterReturning (not @Around or @Before): audit logs should only record
 * actions that ACTUALLY SUCCEEDED - if deleteProduct() throws an exception
 * partway through, there's nothing meaningful to audit (nothing was actually
 * deleted). @AfterReturning only fires when the underlying method completes
 * normally, which is exactly the semantic we want: "record what WAS done," not
 * "record what was attempted."
 */
@Aspect
@Component
@RequiredArgsConstructor
public class AuditAspect {

	private static final Logger log = LoggerFactory.getLogger(AuditAspect.class);

	private final AuditLogRepository auditLogRepository;

	@AfterReturning("@annotation(auditable)")
	public void logAuditableAction(JoinPoint joinPoint, Auditable auditable) {
		try {
			String performedBy = resolveCurrentUser();
			String methodSignature = joinPoint.getSignature().toShortString();
			// WHY Arrays.toString on raw args (not a proper JSON
			// serialization): this is a lightweight, best-effort context
			// string for a human skimming logs later - not meant to be
			// machine-parsed. A production system with real compliance
			// requirements would want structured JSON via ObjectMapper
			// here instead - noted as a natural upgrade path.
			String details = Arrays.toString(joinPoint.getArgs());

			AuditLog auditLog = AuditLog.builder().action(auditable.action()).performedBy(performedBy)
					.methodSignature(methodSignature).details(details).build();

			auditLogRepository.save(auditLog);
		} catch (Exception ex) {
			// WHY swallow exceptions here instead of letting them
			// propagate: audit logging is a SECONDARY concern - if writing
			// the audit record itself fails (e.g. a transient DB hiccup),
			// that must NEVER cause the actual business operation (which
			// already succeeded, since @AfterReturning already fired) to
			// appear as a failure to the end user. Log it for ops
			// visibility and move on.
			log.error("Failed to write audit log for action: {}", auditable.action(), ex);
		}
	}

	private String resolveCurrentUser() {
		Authentication auth = SecurityContextHolder.getContext().getAuthentication();
		if (auth != null && auth.isAuthenticated() && !"anonymousUser".equals(auth.getPrincipal())) {
			return auth.getName(); // email, from UserPrincipal.getUsername()
		}
		return "ANONYMOUS";
	}
}