package com.bercam.courseplatform.sync.domain;

import java.util.List;

public record ParsedSyllabus(
        List<SyllabusModule> modules
) {
    public boolean isEmpty() {
        return modules == null || modules.isEmpty();
    }
}
