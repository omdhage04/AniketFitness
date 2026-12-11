package com.aniket.aniketfitness;

import com.aniket.aniketfitness.model.User;
import com.aniket.aniketfitness.repository.UserRepository;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AniketfitnessApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository users;

    @Test
    void contextLoads() {
    }

    @Test
    void allPublicClientAndTrainerRoutesRenderCleanly() throws Exception {
        for (String path : List.of("/", "/login", "/register", "/offline", "/public/about", "/public/contact", "/public/fitness-mindset")) {
            mockMvc.perform(get(path)).andExpect(status().isOk());
        }

        User user = new User();
        user.setEmail("smoke-test@aniketfitness.local");
        user.setFullName("Smoke Tester");
        user.setAge(25);
        user.setRole(User.Role.CLIENT);
        user.setIsActive(true);
        user = users.save(user);

        MockHttpSession clientSession = new MockHttpSession();
        clientSession.setAttribute("AUTH_USER_ID", user.getId().toString());
        clientSession.setAttribute("AUTH_ROLE", "CLIENT");

        for (String path : List.of(
            "/client/dashboard", "/client/profile", "/client/shared-videos",
            "/client/workout-session", "/client/my-progress", "/client/measurements",
            "/client/progress-photos", "/client/health-reports", "/client/attendance",
            "/client/workout-history", "/client/workout-schedule", "/client/notifications",
            "/client/exercise-performance"
        )) {
            mockMvc.perform(get(path).session(clientSession)).andExpect(status().isOk());
        }

        MockHttpSession trainerSession = new MockHttpSession();
        trainerSession.setAttribute("AUTH_USER_ID", user.getId().toString());
        trainerSession.setAttribute("AUTH_ROLE", "TRAINER");

        for (String path : List.of(
            "/trainer/dashboard", "/trainer/clients", "/trainer/exercise-library",
            "/trainer/workout-builder", "/trainer/workout-schedule", "/trainer/attendance",
            "/trainer/analytics", "/trainer/video-library"
        )) {
            mockMvc.perform(get(path).session(trainerSession)).andExpect(status().isOk());
        }
    }
}
