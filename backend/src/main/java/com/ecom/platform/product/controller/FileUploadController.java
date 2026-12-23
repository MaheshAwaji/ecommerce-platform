package com.ecom.platform.product.controller;

import com.ecom.platform.common.response.ApiResponse;
import com.ecom.platform.common.service.FileStorageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * WHY this is a SEPARATE controller from ProductController, not a method added
 * to it: uploading a file and creating/updating a Product entity are two
 * DIFFERENT steps in the real workflow - a seller uploads images FIRST (getting
 * back URLs), THEN includes those URLs in their ProductRequest.imageUrls when
 * creating the product (see ProductRequest, Phase 3). Keeping upload as its own
 * endpoint matches that actual two-step client flow rather than trying to
 * accept multipart file data and JSON product data in a single mixed request
 * (awkward with
 * 
 * @RequestBody validation).
 */
@RestController
@RequestMapping("/api/v1/uploads")
@RequiredArgsConstructor
@Tag(name = "File Upload", description = "Product image upload")
public class FileUploadController {

	private final FileStorageService fileStorageService;

	@PostMapping(value = "/images", consumes = "multipart/form-data")
	@PreAuthorize("hasAnyRole('ADMIN', 'SELLER')")
	@Operation(summary = "Upload one or more product images, returns their URLs")
	public ResponseEntity<ApiResponse<List<String>>> uploadImages(@RequestParam("files") List<MultipartFile> files) {
		List<String> urls = fileStorageService.storeAll(files);
		return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(urls, "Files uploaded successfully"));
	}
}