package com.mathmentor.image;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProblemImageRepository extends JpaRepository<ProblemImage, UUID> {

	Optional<ProblemImage> findByIdAndUserId(UUID id, UUID userId);

	boolean existsByIdAndUserId(UUID id, UUID userId);

	/** Where the content of each of a user's images is stored. */
	@Query("select i.storageKey from ProblemImage i where i.userId = :userId")
	List<String> findStorageKeysByUserId(@Param("userId") UUID userId);

}
