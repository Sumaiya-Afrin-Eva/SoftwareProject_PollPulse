package com.pollpulse.notification;

import java.util.List;

import com.pollpulse.user.RoleName;
import com.pollpulse.user.User;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * Finds the users a broadcast notification should reach.
 *
 * <p>It lives in the notification package because {@code UserRepository} belongs to
 * another team member. Extending the bare {@link Repository} keeps it read-only.
 */
public interface RecipientRepository extends Repository<User, Long> {

    @Query("select distinct u from User u join u.roles r where r.name = :role and u.enabled = true")
    List<User> findEnabledByRole(@Param("role") RoleName role);
}
