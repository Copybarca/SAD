package ru.autodevapp.controller.dto.task;

import jakarta.validation.constraints.NotNull;
import ru.autodevapp.model.entity.TaskStatus;

/**
 * Принимает состояние и при наличии поля обновляет описание результата.
 */
public class UpdateTaskResultRequest {

    @NotNull
    private TaskStatus status;
    private String resultDescription;
    private boolean resultDescriptionPresent;

    public TaskStatus getStatus() {
        return status;
    }

    public void setStatus(TaskStatus status) {
        this.status = status;
    }

    public String getResultDescription() {
        return resultDescription;
    }

    public void setResultDescription(String resultDescription) {
        this.resultDescription = resultDescription;
        this.resultDescriptionPresent = true;
    }

    public boolean hasResultDescription() {
        return resultDescriptionPresent;
    }
}
