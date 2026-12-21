package com.objectiveplatform.services.service;

public class ImportAlreadyRunningException extends RuntimeException {

  public ImportAlreadyRunningException() {
    super("Another import is already running");
  }
}
