package com.bercam.courseplatform.telegram.api;

import java.util.List;

public record ChatListResponse<T>(List<T> items, String nextCursor) {}
