package kg.alatoo.hub.project;

import com.jayway.jsonpath.JsonPath;
import kg.alatoo.hub.PostgresTestConfig;
import kg.alatoo.hub.project.ProjectFixtures.Spec;
import kg.alatoo.hub.project.ProjectFixtures.TestUser;
import kg.alatoo.hub.user.Role;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestConfig.class)
class ProjectCatalogTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ProjectFixtures fixtures;

    @Test
    void fr18_russianIsFoundByAnotherGrammaticalForm() throws Exception {
        long tag = fixtures.tag(TagKind.DOMAIN);
        long id = publicProject(tag);
        fixtures.translation(id, "ru", "Система анализа документов",
                "Работа посвящена распознаванию изображений в медицинских снимках");

        String body = catalog("tagId", tag, "q", "изображения");

        assertThat(ids(body)).containsExactly(id);
    }

    @Test
    void fr18_englishIsFoundByAnotherWordForm() throws Exception {
        long tag = fixtures.tag(TagKind.DOMAIN);
        long id = publicProject(tag);
        fixtures.translation(id, "en", "Mobile wallet", "Students pay for services with mobile payments");

        String body = catalog("tagId", tag, "q", "payment");

        assertThat(ids(body)).containsExactly(id);
    }

    @Test
    void fr18_kyrgyzIsFoundByTheExactWordOnly() throws Exception {
        long tag = fixtures.tag(TagKind.DOMAIN);
        long id = publicProject(tag);
        fixtures.translation(id, "ky", "Кыргыз тили боюнча сөздүк", "Жөнөкөй сөздүк");

        assertThat(ids(catalog("tagId", tag, "q", "сөздүк"))).containsExactly(id);
        assertThat(total(catalog("tagId", tag, "q", "сөздүктөр"))).isZero();
    }

    @Test
    void fr18_projectMatchingInTwoLanguagesIsListedOnce() throws Exception {
        long tag = fixtures.tag(TagKind.TECHNOLOGY);
        long id = publicProject(tag);
        fixtures.translation(id, "ru", "Python для студентов", "Курс программирования на Python");
        fixtures.translation(id, "en", "Python for students", "A programming course in Python");

        String body = catalog("tagId", tag, "q", "Python");

        assertThat(total(body)).isEqualTo(1);
        assertThat(ids(body)).containsExactly(id);
    }

    @Test
    void fr18_blankQueryListsLikeNoQuery() throws Exception {
        long tag = fixtures.tag(TagKind.DOMAIN);
        long first = publicProject(tag);
        long second = publicProject(tag);
        fixtures.translation(first, "en", "First", "First project");
        fixtures.translation(second, "en", "Second", "Second project");

        assertThat(ids(catalog("tagId", tag, "q", "   "))).isEqualTo(ids(catalog("tagId", tag)));
    }

    @Test
    void fr19_typeYearProgramStatusAndTagFilters() throws Exception {
        TestUser admin = fixtures.user(Role.ADMIN);
        long faculty = fixtures.facultyUnit();
        long programOne = fixtures.program(faculty);
        long programTwo = fixtures.program(faculty);
        long tag = fixtures.tag(TagKind.DOMAIN);
        long otherTag = fixtures.tag(TagKind.TECHNOLOGY);

        long thesisRecruiting = filterProject(admin, ProjectType.THESIS, ProjectStatus.RECRUITING, 2026, programOne, tag);
        long startupRecruiting = filterProject(admin, ProjectType.STARTUP, ProjectStatus.RECRUITING, 2025, null, tag);
        long thesisInProgress = filterProject(admin, ProjectType.THESIS, ProjectStatus.IN_PROGRESS, 2026, programTwo, tag);
        fixtures.tagged(startupRecruiting, otherTag);

        assertThat(ids(catalog("tagId", tag, "type", "THESIS")))
                .containsExactlyInAnyOrder(thesisRecruiting, thesisInProgress);
        assertThat(ids(catalog("tagId", tag, "year", 2025))).containsExactly(startupRecruiting);
        assertThat(ids(catalog("tagId", tag, "programId", programOne))).containsExactly(thesisRecruiting);
        assertThat(ids(catalog("tagId", tag, "status", "IN_PROGRESS"))).containsExactly(thesisInProgress);
        assertThat(ids(catalog("tagId", otherTag))).containsExactly(startupRecruiting);
    }

    @Test
    void fr19_supervisorFilterIsCaseInsensitivePartOfSupervisorName() throws Exception {
        TestUser admin = fixtures.user(Role.ADMIN);
        long tag = fixtures.tag(TagKind.DOMAIN);
        long supervised = filterProject(admin, ProjectType.THESIS, ProjectStatus.RECRUITING, 2026, null, tag);
        fixtures.member(supervised, null, "Айгерим Бекова", MemberRole.SUPERVISOR);
        long memberOnly = filterProject(admin, ProjectType.THESIS, ProjectStatus.RECRUITING, 2026, null, tag);
        fixtures.member(memberOnly, null, "Айгерим Бекова", MemberRole.MEMBER);

        assertThat(ids(catalog("tagId", tag, "supervisor", "бекова"))).containsExactly(supervised);
        assertThat(ids(catalog("tagId", tag, "supervisor", "АЙГЕРИМ"))).containsExactly(supervised);
    }

    @Test
    void fr19_supervisorFilterTreatsWildcardsAsPlainCharacters() throws Exception {
        TestUser admin = fixtures.user(Role.ADMIN);
        long tag = fixtures.tag(TagKind.DOMAIN);
        long supervised = filterProject(admin, ProjectType.THESIS, ProjectStatus.RECRUITING, 2026, null, tag);
        fixtures.member(supervised, null, "Айгерим Бекова", MemberRole.SUPERVISOR);

        assertThat(total(catalog("tagId", tag, "supervisor", "%"))).isZero();
        assertThat(total(catalog("tagId", tag, "supervisor", "_"))).isZero();
        assertThat(total(catalog("tagId", tag, "supervisor", "Бек%"))).isZero();
    }

    @Test
    void fr19_filtersCombineWithAnd() throws Exception {
        TestUser admin = fixtures.user(Role.ADMIN);
        long tag = fixtures.tag(TagKind.DOMAIN);
        long thesisRecruiting = filterProject(admin, ProjectType.THESIS, ProjectStatus.RECRUITING, 2026, null, tag);
        long thesisInProgress = filterProject(admin, ProjectType.THESIS, ProjectStatus.IN_PROGRESS, 2026, null, tag);
        long startup = filterProject(admin, ProjectType.STARTUP, ProjectStatus.RECRUITING, 2026, null, tag);
        fixtures.member(thesisRecruiting, null, "Айгерим Бекова", MemberRole.SUPERVISOR);

        assertThat(ids(catalog("tagId", tag, "type", "THESIS", "year", 2026)))
                .containsExactlyInAnyOrder(thesisRecruiting, thesisInProgress);
        assertThat(ids(catalog("tagId", tag, "type", "THESIS", "status", "RECRUITING")))
                .containsExactly(thesisRecruiting);
        assertThat(ids(catalog("tagId", tag, "type", "THESIS", "status", "RECRUITING", "supervisor", "бекова")))
                .containsExactly(thesisRecruiting);
        assertThat(total(catalog("tagId", tag, "type", "STARTUP", "supervisor", "бекова"))).isZero();
        assertThat(ids(catalog("tagId", tag, "type", "STARTUP"))).containsExactly(startup);
    }

    @Test
    void fr20_pagesHoldTwentyItemsNewestFirst() throws Exception {
        TestUser admin = fixtures.user(Role.ADMIN);
        long tag = fixtures.tag(TagKind.SDG);
        Instant base = Instant.now().minus(1, ChronoUnit.DAYS);
        List<Long> newestFirst = new ArrayList<>();
        for (int i = 0; i < 25; i++) {
            long id = fixtures.insert(new Spec(admin.id(), ProjectType.THESIS, ProjectStatus.RECRUITING,
                    Visibility.PUBLIC, 2026, null, base.plusSeconds(i)));
            fixtures.tagged(id, tag);
            newestFirst.add(0, id);
        }

        String first = catalog("tagId", tag, "page", 0);
        String second = catalog("tagId", tag, "page", 1);

        assertThat(total(first)).isEqualTo(25);
        assertThat(JsonPath.<Number>read(first, "$.size").intValue()).isEqualTo(20);
        assertThat(JsonPath.<Number>read(first, "$.page").intValue()).isZero();
        assertThat(ids(first)).isEqualTo(newestFirst.subList(0, 20));
        assertThat(ids(second)).isEqualTo(newestFirst.subList(20, 25));
    }

    @Test
    void fr20_searchRanksBestMatchBeforeNewest() throws Exception {
        TestUser admin = fixtures.user(Role.ADMIN);
        long tag = fixtures.tag(TagKind.TECHNOLOGY);
        long titleMatch = fixtures.insert(new Spec(admin.id(), ProjectType.THESIS, ProjectStatus.RECRUITING,
                Visibility.PUBLIC, 2026, null, Instant.now().minus(2, ChronoUnit.DAYS)));
        fixtures.translation(titleMatch, "en", "Quantum sensors", "Sensors for measurement");
        long abstractMatch = fixtures.insert(new Spec(admin.id(), ProjectType.THESIS, ProjectStatus.RECRUITING,
                Visibility.PUBLIC, 2026, null, Instant.now()));
        fixtures.translation(abstractMatch, "en", "Sensor networks", "Quantum effects in networks");
        fixtures.tagged(titleMatch, tag);
        fixtures.tagged(abstractMatch, tag);

        assertThat(ids(catalog("tagId", tag))).containsExactly(abstractMatch, titleMatch);
        assertThat(ids(catalog("tagId", tag, "q", "quantum"))).containsExactly(titleMatch, abstractMatch);
    }

    @Test
    void fr20_negativePageIsBadRequest() throws Exception {
        mvc.perform(get("/api/projects").param("page", "-1")).andExpect(status().isBadRequest());
    }

    @Test
    void fr24_mineListsOnlyProjectsWhereTheSignedInUserIsAMember() throws Exception {
        TestUser student = fixtures.user(Role.STUDENT);
        long tag = fixtures.tag(TagKind.DOMAIN);
        long mine = publicProject(tag);
        fixtures.member(mine, student.id(), "Member", MemberRole.MEMBER);
        publicProject(tag);

        String body = mvc.perform(get("/api/projects").param("mine", "true").with(user(student.email())))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(ids(body)).containsExactly(mine);
    }

    @Test
    void fr24_mineIsAnEmptyPageForAGuest() throws Exception {
        long tag = fixtures.tag(TagKind.DOMAIN);
        publicProject(tag);

        assertThat(total(catalog("tagId", tag, "mine", "true"))).isZero();
    }

    @Test
    void fr19_referenceListsActiveUnitsProgramsTagsAndSupervisorsWithoutEmails() throws Exception {
        TestUser supervisor = fixtures.user(Role.SUPERVISOR);
        long faculty = fixtures.facultyUnit();
        long program = fixtures.program(faculty);
        long tag = fixtures.tag(TagKind.DOMAIN);

        String body = mvc.perform(get("/api/reference"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(JsonPath.<List<Object>>read(body, "$.units[?(@.type == 'FACULTY')]")).isNotEmpty();
        assertThat(JsonPath.<List<Number>>read(body, "$.programs[*].id").stream().map(Number::longValue).toList())
                .contains(program);
        assertThat(JsonPath.<List<Number>>read(body, "$.tags[*].id").stream().map(Number::longValue).toList())
                .contains(tag);
        assertThat(JsonPath.<List<Number>>read(body, "$.supervisors[*].id").stream().map(Number::longValue).toList())
                .contains(supervisor.id());
        assertThat(body).doesNotContain("@");
    }

    private long publicProject(long tag) {
        TestUser admin = fixtures.user(Role.ADMIN);
        long id = fixtures.project(admin, ProjectType.THESIS, ProjectStatus.RECRUITING, Visibility.PUBLIC);
        fixtures.tagged(id, tag);
        return id;
    }

    private long filterProject(TestUser owner, ProjectType type, ProjectStatus status, int year, Long programId, long tag) {
        long id = fixtures.insert(new Spec(owner.id(), type, status, Visibility.PUBLIC, year, programId, Instant.now()));
        fixtures.tagged(id, tag);
        return id;
    }

    private String catalog(Object... nameValues) throws Exception {
        var request = get("/api/projects");
        for (int i = 0; i < nameValues.length; i += 2) {
            request.param(nameValues[i].toString(), nameValues[i + 1].toString());
        }
        return mvc.perform(request)
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    private static List<Long> ids(String body) {
        return JsonPath.<List<Number>>read(body, "$.items[*].id").stream()
                .map(Number::longValue)
                .collect(Collectors.toList());
    }

    private static long total(String body) {
        return JsonPath.<Number>read(body, "$.total").longValue();
    }
}
