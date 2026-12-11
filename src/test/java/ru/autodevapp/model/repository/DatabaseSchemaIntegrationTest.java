package ru.autodevapp.model.repository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.PersistenceContext;
import org.hibernate.SessionFactory;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import ru.autodevapp.model.entity.AffectedClass;
import ru.autodevapp.model.entity.DevelopmentTask;
import ru.autodevapp.model.entity.ScrumBoardItem;
import ru.autodevapp.model.entity.TaskAction;
import ru.autodevapp.model.entity.TaskStatus;
import ru.autodevapp.model.web.service.WebPortalService;

import java.util.List;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(useMainMethod = SpringBootTest.UseMainMethod.ALWAYS)
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class DatabaseSchemaIntegrationTest {

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16-alpine")
            .withDatabaseName("auto_dev_app_test")
            .withUsername("test")
            .withPassword("test")
            .withInitScript("db/application-user.sql")
            .withNetworkMode(System.getenv().getOrDefault("TEST_DOCKER_NETWORK", "bridge"));

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", DatabaseSchemaIntegrationTest::jdbcUrl);
        registry.add("spring.datasource.username", () -> "sad_app_test");
        registry.add("spring.datasource.password", () -> "test-app-password");
    }

    static String jdbcUrl() {
        String networkName = System.getenv("TEST_DOCKER_NETWORK");
        if (networkName == null || networkName.isBlank()) {
            return POSTGRES.getJdbcUrl();
        }
        String networkHost = POSTGRES.getContainerInfo().getNetworkSettings()
                .getNetworks().get(networkName).getIpAddress();
        return "jdbc:postgresql://" + networkHost + ":5432/" + POSTGRES.getDatabaseName();
    }

    @Autowired
    DevelopmentTaskRepository taskRepository;

    @Autowired
    AffectedClassRepository affectedClassRepository;

    @Autowired
    TaskActionRepository actionRepository;

    @Autowired
    ScrumBoardItemRepository scrumRepository;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Autowired
    MockMvc mvc;

    @Autowired
    WebPortalService webPortalService;

    @Autowired
    EntityManagerFactory entityManagerFactory;

    @PersistenceContext
    EntityManager entityManager;

    @Test
    void applicationConnectsWithoutServerAdministrationPrivileges() {
        assertThat(jdbcTemplate.queryForObject("SELECT current_user", String.class))
                .isEqualTo("sad_app_test");
        assertThat(jdbcTemplate.queryForObject(
                "SELECT rolsuper OR rolcreatedb FROM pg_roles WHERE rolname = current_user",
                Boolean.class))
                .isFalse();
    }

    @Test
    void liquibaseSchemaPersistsEveryModel() {
        DevelopmentTask task = taskRepository.saveAndFlush(
                new DevelopmentTask("API истории", "Сохранить ход выполнения", "planner"));
        affectedClassRepository.saveAndFlush(
                new AffectedClass(task, "ru.example.TaskService", "Добавлен журнал"));
        actionRepository.saveAndFlush(
                new TaskAction(task, "Создана миграция", "Таблицы доступны"));
        scrumRepository.saveAndFlush(
                new ScrumBoardItem("API истории", "Добавить endpoints", "planner"));

        assertThat(taskRepository.findById(task.getId())).isPresent();
        assertThat(affectedClassRepository.findAllByTaskIdOrderByCreatedAtAscIdAsc(task.getId()))
                .extracting(AffectedClass::getClassName)
                .containsExactly("ru.example.TaskService");
        assertThat(actionRepository.findAllByTaskIdOrderByCreatedAtAscIdAsc(task.getId()))
                .extracting(TaskAction::getActionDescription)
                .containsExactly("Создана миграция");
        assertThat(scrumRepository.findAllByOrderByCreatedAtDescIdDesc())
                .extracting(ScrumBoardItem::getModule)
                .contains("planner");
    }

    @Test
    void sameClassCannotBeAddedTwiceToOneTask() {
        DevelopmentTask task = taskRepository.saveAndFlush(
                new DevelopmentTask("Уникальность", "Не дублировать класс", "data"));
        affectedClassRepository.saveAndFlush(new AffectedClass(task, "TaskService", "Первое изменение"));

        assertThatThrownBy(() -> affectedClassRepository.saveAndFlush(
                new AffectedClass(task, "TaskService", "Повторное изменение")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void deletingTaskCascadesToItsDetails() {
        DevelopmentTask task = taskRepository.saveAndFlush(
                new DevelopmentTask("Удаление", "Удалить детали", "users"));
        affectedClassRepository.saveAndFlush(new AffectedClass(task, "UserService", "Изменён"));
        actionRepository.saveAndFlush(new TaskAction(task, "Удаление", null));

        taskRepository.deleteById(task.getId());
        taskRepository.flush();

        assertThat(affectedClassRepository.findAllByTaskIdOrderByCreatedAtAscIdAsc(task.getId())).isEmpty();
        assertThat(actionRepository.findAllByTaskIdOrderByCreatedAtAscIdAsc(task.getId())).isEmpty();
    }

    @Test
    void actionsAreReadInStableChronologicalOrder() {
        DevelopmentTask task = taskRepository.saveAndFlush(
                new DevelopmentTask("Порядок", "Вернуть историю", "eam"));
        TaskAction first = actionRepository.saveAndFlush(new TaskAction(task, "Первое", null));
        TaskAction second = actionRepository.saveAndFlush(new TaskAction(task, "Второе", "Готово"));

        List<TaskAction> actions = actionRepository.findAllByTaskIdOrderByCreatedAtAscIdAsc(task.getId());

        assertThat(actions).extracting(TaskAction::getId)
                .containsExactly(first.getId(), second.getId());
    }

    @Test
    @Transactional
    void statusOnlyPatchKeepsTheRecordedResult() throws Exception {
        DevelopmentTask task = new DevelopmentTask("Сохранить результат", "Проверка обновления", "sad");
        task.updateResult(TaskStatus.COMPLETED, "Первый результат");
        taskRepository.saveAndFlush(task);

        mvc.perform(patch("/api/v1/tasks/{taskId}/result", task.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"IN_PROGRESS\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.resultDescription").value("Первый результат"));

        mvc.perform(patch("/api/v1/tasks/{taskId}/result", task.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"COMPLETED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.resultDescription").value("Первый результат"));

        taskRepository.flush();
        entityManager.clear();
        assertThat(taskRepository.findById(task.getId()).orElseThrow().getResultDescription())
                .isEqualTo("Первый результат");
    }

    @Test
    @Transactional
    void explicitNullStillClearsResultForAnOpenTask() throws Exception {
        DevelopmentTask task = new DevelopmentTask("Очистить результат", "Проверка обновления", "sad");
        task.updateResult(TaskStatus.COMPLETED, "Первый результат");
        taskRepository.saveAndFlush(task);

        mvc.perform(patch("/api/v1/tasks/{taskId}/result", task.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"IN_PROGRESS\",\"resultDescription\":null}"))
                .andExpect(status().isOk());

        taskRepository.flush();
        entityManager.clear();
        assertThat(taskRepository.findById(task.getId()).orElseThrow().getResultDescription()).isNull();
    }

    @Test
    @Transactional
    void dashboardLoadsOnlyRecentEntitiesAndKeepsFullCounts() {
        var tasks = IntStream.rangeClosed(1, 7)
                .mapToObj(index -> new DevelopmentTask("Задача обзора " + index, "Проверка", "sad"))
                .toList();
        var scrumItems = IntStream.rangeClosed(1, 7)
                .mapToObj(index -> new ScrumBoardItem("Запись обзора " + index, "Проверка", "sad"))
                .toList();
        taskRepository.saveAllAndFlush(tasks);
        scrumRepository.saveAllAndFlush(scrumItems);
        long totalTasks = taskRepository.count();
        long totalScrumItems = scrumRepository.count();
        entityManager.clear();

        var statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        boolean wasEnabled = statistics.isStatisticsEnabled();
        statistics.setStatisticsEnabled(true);
        statistics.clear();
        try {
            var dashboard = webPortalService.loadDashboard();

            assertThat(dashboard.totalTasks()).isEqualTo(totalTasks);
            assertThat(dashboard.scrumCount()).isEqualTo(totalScrumItems);
            assertThat(dashboard.recentTasks()).hasSize(5);
            assertThat(dashboard.recentScrumItems()).hasSize(5);
            assertThat(statistics.getEntityLoadCount()).isLessThanOrEqualTo(10);
        } finally {
            statistics.setStatisticsEnabled(wasEnabled);
        }
    }
}
