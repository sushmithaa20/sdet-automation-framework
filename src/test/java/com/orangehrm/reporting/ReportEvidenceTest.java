package com.orangehrm.reporting;

import java.nio.file.Files;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.xml.sax.SAXException;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

public class ReportEvidenceTest {
    @Rule
    public TemporaryFolder temporaryFolder = new TemporaryFolder();

    @Test
    public void extractsEveryFailureWithoutCountingKeywordStatusesAsScenarios() throws Exception {
        var output = temporaryFolder.newFile().toPath();
        Files.writeString(output, """
                <robot><suite>
                  <test name="works"><kw name="step"><status status="PASS"/></kw><status status="PASS"/></test>
                  <test name="fails"><kw name="failed step"><msg level="FAIL">Timeout</msg>
                    <status status="FAIL"/></kw><status status="FAIL"/></test>
                  <test name="setup fails"><kw name="BEFORE hook"><msg level="FAIL">Connection refused</msg>
                    <status status="FAIL"/></kw><status status="FAIL"/></test>
                  <test name="skipped"><status status="SKIP"/></test>
                </suite></robot>
                """);
        var summary = ReportEvidence.read(output);
        assertEquals(1, summary.passed());
        assertEquals(2, summary.failed());
        assertEquals(1, summary.skipped());
        assertEquals("failed step", summary.failures().get(0).failedSteps().get(0).step());
        assertEquals("FAIL: Timeout", summary.failures().get(0).failedSteps().get(0).messages().get(0));
        assertEquals("setup fails", summary.failures().get(1).scenario());
    }

    @Test
    public void rejectsXmlWithExternalEntities() throws Exception {
        var output = temporaryFolder.newFile().toPath();
        Files.writeString(output, """
                <!DOCTYPE robot [<!ENTITY xxe SYSTEM "file:///etc/passwd">]>
                <robot><suite><test name="&xxe;"><status status="FAIL"/></test></suite></robot>
                """);
        assertThrows(SAXException.class, () -> ReportEvidence.read(output));
    }
}
