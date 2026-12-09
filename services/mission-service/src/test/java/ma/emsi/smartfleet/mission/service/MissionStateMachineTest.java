package ma.emsi.smartfleet.mission.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Machine à états des missions : seules les transitions définies sont autorisées. */
class MissionStateMachineTest {

    @Test
    void transitionsAutorisees() {
        assertThat(MissionStateMachine.canTransition("BROUILLON", "ASSIGNÉE")).isTrue();
        assertThat(MissionStateMachine.canTransition("ASSIGNÉE", "EN_COURS")).isTrue();
        assertThat(MissionStateMachine.canTransition("EN_COURS", "SUSPENDUE")).isTrue();
        assertThat(MissionStateMachine.canTransition("SUSPENDUE", "EN_COURS")).isTrue();
        assertThat(MissionStateMachine.canTransition("EN_COURS", "TERMINÉE")).isTrue();
    }

    @Test
    void transitionsInterdites() {
        assertThat(MissionStateMachine.canTransition("BROUILLON", "EN_COURS")).isFalse(); // pas sans validation
        assertThat(MissionStateMachine.canTransition("ASSIGNÉE", "TERMINÉE")).isFalse(); // pas sans démarrage
        assertThat(MissionStateMachine.canTransition("TERMINÉE", "EN_COURS")).isFalse(); // terminal
        assertThat(MissionStateMachine.canTransition("TERMINÉE", "SUSPENDUE")).isFalse();
        assertThat(MissionStateMachine.canTransition("SUSPENDUE", "TERMINÉE")).isFalse();
        assertThat(MissionStateMachine.canTransition(null, "ASSIGNÉE")).isFalse();
        assertThat(MissionStateMachine.canTransition("BROUILLON", null)).isFalse();
    }
}
