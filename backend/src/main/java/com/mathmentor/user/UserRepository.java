package com.mathmentor.user;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, UUID> {

	/** Pass an address normalised with {@link EmailAddress#normalize(String)}. */
	Optional<User> findByEmail(String email);

	boolean existsByEmail(String email);

}
