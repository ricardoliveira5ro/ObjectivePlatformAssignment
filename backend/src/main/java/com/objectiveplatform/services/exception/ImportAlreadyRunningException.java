package com.objectiveplatform.services.exception;

public class ImportAlreadyRunningException extends RuntimeException {

  public ImportAlreadyRunningException() {
    super("Another import is already running");
  }
}
