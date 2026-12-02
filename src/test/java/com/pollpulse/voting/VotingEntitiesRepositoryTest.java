package com.pollpulse.voting;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.lang.reflect.Field;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Locale;

import com.pollpulse.election.Election;
import com.pollpulse.election.ElectionRepository;
import com.pollpulse.user.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;

@DataJpaTest
@ActiveProfiles("test")
class VotingEntitiesRepositoryTest {

    private static final LocalDateTime START = LocalDateTime.of(2030, 1, 10, 9, 0);

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private ElectionRepository electionRepository;

    @Autowired
    private VoterRegistryRepository voterRegistryRepository;

    private Election election;

    private User student;

    @BeforeEach
    void setUp() {
        User commissioner = entityManager.persist(newUser("Election Commissioner", "commissioner@pollpulse.test"));
        election = electionRepository.saveAndFlush(
                new Election("Student Council 2030", "Annual election", START, START.plusHours(8), commissioner));
        student = entityManager.persist(newUser("Campus Student", "student@pollpulse.test"));
    }

    @Test
    void shouldRejectVoter_whenRegisteredTwiceForSameElection() {
        voterRegistryRepository.saveAndFlush(new VoterRegistry(election, student));

        assertThat(voterRegistryRepository.existsByElectionIdAndUserId(election.getId(), student.getId())).isTrue();
        assertThat(voterRegistryRepository.countByElectionId(election.getId())).isEqualTo(1);

        assertThatThrownBy(() -> voterRegistryRepository.saveAndFlush(new VoterRegistry(election, student)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void shouldDeclareNoVoterField_whenVoteIsInspected() {
        Field[] fields = Vote.class.getDeclaredFields();

        assertThat(Arrays.stream(fields)
                .map(Field::getType)
                .anyMatch(type -> User.class.isAssignableFrom(type)))
                .as("A vote must not reference the voter, or the ballot stops being anonymous")
                .isFalse();

        assertThat(Arrays.stream(fields)
                .map(Field::getName)
                .anyMatch(name -> name.toLowerCase(Locale.ROOT).contains("user")))
                .as("A vote must not name the voter, even indirectly")
                .isFalse();
    }

    private static User newUser(String name, String email) {
        User user = new User();
        user.setName(name);
        user.setEmail(email);
        user.setPasswordHash("not-a-real-hash");
        return user;
    }
}
