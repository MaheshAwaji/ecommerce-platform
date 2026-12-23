package com.ecom.platform.common.aop;

import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * WHY AOP for logging instead of a log.info() line at the start of every
 * service method: without AOP, every single method in every service class would
 * need identical boilerplate (log entry, log exit, log timing, log exceptions)
 * - that's a CROSS-CUTTING CONCERN, the exact problem AOP solves. One aspect
 * here covers EVERY method in EVERY class under com.ecom.platform..service..
 * without touching a single service file.
 *
 * WHY target the service layer specifically (not controllers or repositories):
 * controllers are thin (Phase 3 design) - logging there is redundant with
 * logging the service call underneath. Repositories are Spring Data-generated
 * proxies - the actual business operation worth timing/logging is the SERVICE
 * method that orchestrates repository calls, not the raw DB call itself.
 */
@Aspect
@Component
public class LoggingAspect {

	private static final Logger log = LoggerFactory.getLogger(LoggingAspect.class);

	// WHY this exact pointcut expression: matches every method, in every
	// class, in every subpackage of com.ecom.platform, whose package name
	// contains ".service." - this single expression covers
	// ProductServiceImpl, OrderServiceImpl, CartServiceImpl, etc. without
	// listing them individually, and automatically includes any NEW
	// service class added later with zero changes to this aspect.
	@Pointcut("execution(* com.ecom.platform..service..*(..))")
	public void serviceLayer() {
	}

	/**
	 * WHY @Around (not separate @Before/@AfterReturning/@AfterThrowing):
	 * 
	 * @Around is the only advice type that can measure ELAPSED TIME - it wraps the
	 *         entire method call, so we can capture a start timestamp, let the real
	 *         method run via proceed(), then measure how long it took. This single
	 *         method replaces what would otherwise be three separate advice
	 *         methods.
	 */
	@Around("serviceLayer()")
	public Object logMethodExecution(ProceedingJoinPoint joinPoint) throws Throwable {
		String className = joinPoint.getSignature().getDeclaringTypeName();
		String methodName = joinPoint.getSignature().getName();

		long start = System.currentTimeMillis();
		log.debug("-> Entering {}.{}()", className, methodName);

		try {
			// WHY proceed() is the critical call: this is what actually
			// INVOKES the real, original method. Forgetting to call this
			// (or not returning its result) would SILENTLY SKIP the
			// actual business logic - a genuinely dangerous AOP mistake -
			// the method would appear to "succeed" but never really run.
			Object result = joinPoint.proceed();

			long elapsed = System.currentTimeMillis() - start;
			log.debug("<- Exiting {}.{}() in {}ms", className, methodName, elapsed);

			// WHY warn (not just debug) on slow calls: this turns the
			// aspect into a lightweight, zero-config performance monitor -
			// anything crossing 500ms shows up in logs at WARN level even
			// in production where DEBUG logging is usually off, flagging
			// a candidate for the N+1/indexing investigation techniques
			// from Phase 2.
			if (elapsed > 500) {
				log.warn("SLOW METHOD: {}.{}() took {}ms", className, methodName, elapsed);
			}

			return result;
		} catch (Exception ex) {
			long elapsed = System.currentTimeMillis() - start;
			log.error("Exception in {}.{}() after {}ms: {}", className, methodName, elapsed, ex.getMessage());
			// WHY re-throw instead of swallowing: this aspect's job is
			// OBSERVABILITY, not error handling - GlobalExceptionHandler
			// (Phase 3) still needs to receive this exception to produce
			// the correct HTTP response. Swallowing it here would turn
			// every failure into a silent success from the caller's
			// perspective - a severe bug.
			throw ex;
		}
	}

	/**
	 * WHY a SEPARATE, simpler advice just for controllers logging incoming
	 * requests: this fires BEFORE the request even reaches the service layer,
	 * giving a clear "a request for X arrived" log line distinct from "the service
	 * processed it" - useful for correlating what the client asked for versus what
	 * actually executed underneath, especially once correlation IDs are added
	 * (Phase 8).
	 */
	@Before("execution(* com.ecom.platform..controller..*(..))")
	public void logControllerEntry(JoinPoint joinPoint) {
		log.info("API call: {}.{}()", joinPoint.getSignature().getDeclaringTypeName(),
				joinPoint.getSignature().getName());
	}
}