package dev.wiame.sentinel_api.response;

public interface ResponseCommand {
    void execute();
    void undo();
}