package ru.autodevapp.model.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.autodevapp.model.entity.DevelopmentTask;
import ru.autodevapp.model.entity.TaskStatus;

import java.util.List;
import java.util.Optional;

/**
 * Предоставляет persistence-операции для основных задач агентов.
 */
public interface DevelopmentTaskRepository extends JpaRepository<DevelopmentTask, Long> {

    List<DevelopmentTask> findAllByOrderByCreatedAtDescIdDesc();

    List<DevelopmentTask> findAllByModuleIgnoreCaseOrderByCreatedAtDescIdDesc(String module);

    List<DevelopmentTask> findAllByStatusOrderByCreatedAtDescIdDesc(TaskStatus status);

    List<DevelopmentTask> findAllByModuleIgnoreCaseAndStatusOrderByCreatedAtDescIdDesc(
            String module, TaskStatus status);

    List<DevelopmentTask> findByOrderByCreatedAtDescIdDesc(Limit limit);

    @Query("select task.status as status, count(task) as total from DevelopmentTask task group by task.status")
    List<StatusCount> countGroupedByStatus();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select task from DevelopmentTask task where task.id = :id")
    Optional<DevelopmentTask> findForUpdateById(@Param("id") Long id);

    interface StatusCount {
        TaskStatus getStatus();

        long getTotal();
    }
}
