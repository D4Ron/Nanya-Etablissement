package com.nanya.etablissement.core;

import com.nanya.etablissement.core.org.Installation;
import com.nanya.etablissement.core.org.ModuleKey;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** The default installation is Nanya Établissement: the learning platform does not exist for anyone. */
class EditionTest extends ApiTest {

    @Test
    void theLearningPlatformIsInvisibleInAnEtablissementInstallation() throws Exception {
        String admin = login("admin@nanya.test");
        get("/api/establishments/modules", admin, null).andExpect(status().isOk())
                .andExpect(jsonPath("$[*].key", hasItems("SCHOOL", "ACADEMICS", "FINANCE", "UNIVERSITY", "PRESCHOOL")))
                .andExpect(jsonPath("$[*].key", not(hasItem("LEARNING")))).andExpect(jsonPath("$[*].key", not(hasItem("TUTOR"))));
        // tokoin has LEARNING stored from the demo data: it is not shown, nor usable.
        get("/api/me", login("direction@nanya.test"), null).andExpect(jsonPath("$.establishments[0].modules", not(hasItem("LEARNING"))));
        get("/api/establishments/current", admin, "tokoin").andExpect(jsonPath("$.modules", not(hasItem("LEARNING"))));
        send(put("/api/establishments/tokoin/modules"), "[\"SCHOOL\",\"LEARNING\"]", admin, null).andExpect(status().isBadRequest());

        get("/api/learning/subjects", login("parent@nanya.test"), null).andExpect(status().isNotFound());
        get("/api/public/offers", null, null).andExpect(status().isNotFound());
        send(post("/api/auth/signup/learner"), "{\"name\":\"X\",\"email\":\"x@exemple.test\",\"password\":\"motdepasse1\"}", null, null)
                .andExpect(status().isNotFound());
        send(post("/api/tutor/conversations"), "{\"product\":\"SCHOOL\"}", login("parent@nanya.test"), null).andExpect(status().isNotFound());
    }

    @Test
    void editionsCanBeExtendedOrReducedWithModules() {
        var school = new Installation(Installation.Edition.SCHOOL, "", "");
        assertThat(school.modules()).containsExactlyInAnyOrder(ModuleKey.LEARNING, ModuleKey.TUTOR);

        var withLearning = new Installation(Installation.Edition.ETABLISSEMENT, "TUTOR", "");
        assertThat(withLearning.modules()).contains(ModuleKey.TUTOR, ModuleKey.LEARNING, ModuleKey.SCHOOL);
        assertThat(withLearning.learningPlatform()).isTrue();

        // Without ACADEMICS, the university track (which needs it) goes too.
        var small = new Installation(Installation.Edition.ETABLISSEMENT, "", "academics");
        assertThat(small.modules()).containsExactlyInAnyOrder(ModuleKey.SCHOOL, ModuleKey.FINANCE, ModuleKey.PRESCHOOL, ModuleKey.ACCESS);
        assertThat(new Installation(Installation.Edition.ETABLISSEMENT, "", "").learningPlatform()).isFalse();
    }
}
