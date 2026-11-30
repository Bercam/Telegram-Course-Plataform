package com.bercam.courseplatform.sync.domain;

import java.util.List;

public record SyllabusModule(
        String moduleTitle,
        List<SyllabusTopic> topics
) {}
