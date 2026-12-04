package com.pollpulse.voting;

import java.util.List;

import com.pollpulse.user.RoleName;
import com.pollpulse.user.User;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * Read-only user queries owned by the voting module. Extends {@link Repository}
 * instead of {@code JpaRepository} so it cannot be used to create, change or
 * delete users.
 */
public interface VoterUserRepository extends Repository<User, Long> {

    /** Every enabled user holding the given role, used to auto-register voters. */
    @Query("select u from User u join u.roles r where r.name = :role and u.enabled = true order by u.id")
    List<User> findEnabledByRole(@Param("role") RoleName role);
}
