package com.orangehrm.reporting;

import com.orangehrm.mobile.AppiumServiceManager;
import io.cucumber.messages.types.Envelope;
import io.cucumber.plugin.ConcurrentEventListener;
import io.cucumber.plugin.event.EventPublisher;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;

public final class ReportArchivePlugin implements ConcurrentEventListener {
    @Override
    public void setEventPublisher(EventPublisher publisher) {
        publisher.registerHandlerFor(Envelope.class, this::archiveWhenFinished);
    }

    private void archiveWhenFinished(Envelope envelope) {
        if (envelope.getTestRunFinished().isPresent()) {
            Path archive = RobotReport.archive(Path.of("target", "robot"), Path.of("target"),
                    Path.of("src", "test", "resources", "reports"), Instant.now(), ZoneId.systemDefault());
            AppiumServiceManager.currentRun().copyLogsTo(archive);
            EmailReport.sendIfEnabled(System.getenv(), archive);
        }
    }
}
