package com.mathmentor.image;

import java.io.IOException;
import java.time.Duration;
import java.util.UUID;

import com.mathmentor.common.ApiException;
import com.mathmentor.common.ApiResponse;
import com.mathmentor.security.CurrentUser;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** Uploading photos of problems and reading them as LaTeX. */
@RestController
@RequestMapping("/api/v1/images")
public class ImageController {

	private final ImageService imageService;

	public ImageController(ImageService imageService) {
		this.imageService = imageService;
	}

	@PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	@ResponseStatus(HttpStatus.CREATED)
	public ApiResponse<ImageResponse> upload(@AuthenticationPrincipal Jwt jwt, @RequestPart("file") MultipartFile file) {
		byte[] content;
		try {
			content = file.getBytes();
		}
		catch (IOException ex) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "MALFORMED_REQUEST", "The uploaded file could not be read.");
		}
		return ApiResponse.ok(this.imageService.upload(CurrentUser.id(jwt), content));
	}

	@GetMapping("/{imageId}")
	public ApiResponse<ImageResponse> get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID imageId) {
		return ApiResponse.ok(this.imageService.get(CurrentUser.id(jwt), imageId));
	}

	/** The image itself. Not wrapped in the envelope: the body is the file. */
	@GetMapping("/{imageId}/content")
	public ResponseEntity<byte[]> content(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID imageId) {
		ImageService.Content content = this.imageService.content(CurrentUser.id(jwt), imageId);
		return ResponseEntity.ok()
			.contentType(MediaType.parseMediaType(content.contentType()))
			// An image never changes once uploaded, but it is private to one user.
			.cacheControl(CacheControl.maxAge(Duration.ofHours(1)).cachePrivate())
			// Browsers must use the declared type and must not run the file as a page.
			.header("X-Content-Type-Options", "nosniff")
			.header("Content-Security-Policy", "default-src 'none'; sandbox")
			.body(content.bytes());
	}

	@DeleteMapping("/{imageId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID imageId) {
		this.imageService.delete(CurrentUser.id(jwt), imageId);
	}

}
