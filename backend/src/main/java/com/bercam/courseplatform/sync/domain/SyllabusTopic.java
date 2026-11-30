package com.bercam.courseplatform.sync.domain;

import java.util.List;

public record SyllabusTopic(
        String topicTitle,
        List<String> hashtags
) {}
