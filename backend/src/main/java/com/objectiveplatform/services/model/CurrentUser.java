package com.objectiveplatform.services.model;

public record CurrentUser(
  String username,
  boolean isAdmin
) {}
