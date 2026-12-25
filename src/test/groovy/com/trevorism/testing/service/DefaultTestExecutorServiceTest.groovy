package com.trevorism.testing.service

import com.trevorism.data.Repository
import com.trevorism.event.EventClient
import com.trevorism.https.SecureHttpClient
import com.trevorism.testing.model.TestError
import com.trevorism.testing.model.TestEvent
import com.trevorism.testing.model.TestMetadata
import com.trevorism.testing.model.TestSuite
import org.junit.jupiter.api.Test

import java.time.Instant

class DefaultTestExecutorServiceTest {

    private static final Date RAN_AT = Date.from(Instant.parse("2026-12-25T14:30:00Z"))

    private static void setField(Object target, String fieldName, Object value) {
        def field = target.class.getDeclaredField(fieldName)
        field.accessible = true
        field.set(target, value)
    }

    @Test
    void testExecuteTestSuite() {
        TestExecutorService testExecutorService = new DefaultTestExecutorService()
        setField(testExecutorService, "githubClient", { x, y -> true } as GithubClient)
        setField(testExecutorService, "testMetadataService", {x -> new TestMetadata(disabled: false) } as TestMetadataService)
        assert testExecutorService.executeTestSuite(new TestSuite(id: "4731055747629056", name: "acceptance_endpoint-tester", source: "endpoint-tester", kind: "cucumber"))
    }

    @Test
    void testExecuteDisabledTestSuite() {
        TestExecutorService testExecutorService = new DefaultTestExecutorService()
        setField(testExecutorService, "githubClient", { x, y -> true } as GithubClient)
        setField(testExecutorService, "testMetadataService", {x -> new TestMetadata(disabled: true) } as TestMetadataService)
        assert !testExecutorService.executeTestSuite(new TestSuite(id: "4731055747629056", name: "acceptance_endpoint-tester", source: "endpoint-tester", kind: "cucumber"))
    }

    @Test
    void testUpdateTestSuiteFromStatus() {
        TestExecutorService testExecutorService = new DefaultTestExecutorService()
        def testSuite = testExecutorService.updateTestSuiteFromEvent(new TestEvent())
        assert !testSuite
    }

    @Test
    void testNoErrorCreatedWhenFailureHasZeroTests() {
        List<TestSuite> persisted = []
        List<TestError> errors = []
        DefaultTestExecutorService testExecutorService = recordingExecutor(persisted, errors)

        testExecutorService.updateTestSuiteFromEvent(failureEvent(0))

        assert errors.isEmpty()
    }

    @Test
    void testErrorCreatedWhenFailureHasTests() {
        List<TestSuite> persisted = []
        List<TestError> errors = []
        DefaultTestExecutorService testExecutorService = recordingExecutor(persisted, errors)

        testExecutorService.updateTestSuiteFromEvent(failureEvent(5))

        assert errors.size() == 1
        assert errors.first().source == "my-service"
    }

    @Test
    void testFailingRunIsPersistedAsFailed() {
        List<TestSuite> persisted = []
        DefaultTestExecutorService testExecutorService = recordingExecutor(persisted, [])

        testExecutorService.updateTestSuiteFromEvent(failureEvent(5))

        assert persisted.size() == 1
        assert !persisted.first().lastRunSuccess
    }

    @Test
    void testPassingRunIsPersistedAsPassedAndRaisesNoError() {
        List<TestSuite> persisted = []
        List<TestError> errors = []
        DefaultTestExecutorService testExecutorService = recordingExecutor(persisted, errors)

        testExecutorService.updateTestSuiteFromEvent(new TestEvent(service: "my-service", kind: "cucumber",
                success: true, numberOfTests: 12, durationMillis: 7000, date: RAN_AT))

        assert persisted.size() == 1
        assert persisted.first().lastRunSuccess
        assert errors.isEmpty()
    }

    @Test
    void testRunDateAndRuntimeArePersistedBecauseTheFreshnessMonitorReadsThem() {
        List<TestSuite> persisted = []
        DefaultTestExecutorService testExecutorService = recordingExecutor(persisted, [])

        testExecutorService.updateTestSuiteFromEvent(new TestEvent(service: "my-service", kind: "cucumber",
                success: true, numberOfTests: 3, durationMillis: 21400, date: RAN_AT))

        assert persisted.first().lastRunDate == RAN_AT
        assert persisted.first().lastRuntimeSeconds == 21
    }

    @Test
    void testFailureIsStillRecordedWhenTheSuiteIsExpectedToFail() {
        List<TestSuite> persisted = []
        List<TestError> errors = []
        DefaultTestExecutorService testExecutorService = recordingExecutor(persisted, errors,
                new TestMetadata(disabled: false, shouldFail: true))

        testExecutorService.updateTestSuiteFromEvent(failureEvent(5))

        assert !persisted.first().lastRunSuccess
        assert errors.isEmpty()
    }

    @Test
    void testFailureRaisesNoErrorWhenTheSuiteIsDisabled() {
        List<TestError> errors = []
        DefaultTestExecutorService testExecutorService = recordingExecutor([], errors,
                new TestMetadata(disabled: true, shouldFail: false))

        testExecutorService.updateTestSuiteFromEvent(failureEvent(5))

        assert errors.isEmpty()
    }

    private static TestEvent failureEvent(int numberOfTests) {
        new TestEvent(service: "my-service", kind: "cucumber", success: false,
                numberOfTests: numberOfTests, durationMillis: 4000, date: RAN_AT)
    }

    private static DefaultTestExecutorService recordingExecutor(List<TestSuite> persisted, List<TestError> errors,
                                                                TestMetadata metadata = new TestMetadata(disabled: false, shouldFail: false)) {
        DefaultTestExecutorService testExecutorService = new DefaultTestExecutorService()
        TestSuite suite = new TestSuite(id: "1", source: "my-service", kind: "cucumber", lastRunSuccess: false)
        setField(testExecutorService, "testSuiteRepository", [
                filter: { cf -> [suite] },
                update: { id, s -> persisted << s; s }
        ] as Repository<TestSuite>)
        setField(testExecutorService, "errorRepository", [
                create: { e -> errors << e; e }
        ] as Repository<TestError>)
        setField(testExecutorService, "testMetadataService", { id -> metadata } as TestMetadataService)
        return testExecutorService
    }

    @Test
    void testDescriptiveErrorCreatedWhenNoSuiteRegistered() {
        DefaultTestExecutorService testExecutorService = new DefaultTestExecutorService()
        TestError created = null

        setField(testExecutorService, "testSuiteRepository", [filter: { cf -> [] }] as Repository<TestSuite>)
        setField(testExecutorService, "errorRepository", [create: { e -> created = e; e }] as Repository<TestError>)

        TestEvent event = new TestEvent(service: "health-dash", kind: "cucumber", success: true, numberOfTests: 8, date: new Date())
        def result = testExecutorService.updateTestSuiteFromEvent(event)

        assert result == null
        assert created != null
        assert created.source == "health-dash"
        assert created.message.contains("cucumber")
        assert created.message.contains("health-dash")
        assert created.details.reason == "unregistered-suite"
        assert created.details.kind == "cucumber"
        assert created.details.success
        assert created.details.numberOfTests == 8
    }

    @Test
    void testWebTestVerdictIsPublished() {
        List<TestEvent> sent = []
        TestExecutorService testExecutorService = webExecutor(
                '{"service":"event-tester","kind":"web","success":true,"numberOfTests":6}', sent)

        assert testExecutorService.executeTestSuite(
                new TestSuite(id: "5071251278135296", name: "web_event-tester", source: "event-tester", kind: "web"))
        assert sent.size() == 1
        assert sent.first().service == "event-tester"
        assert sent.first().success
    }

    @Test
    void testWebTestWithoutAVerdictIsNotPublished() {
        List<TestEvent> sent = []
        TestExecutorService testExecutorService = webExecutor(
                '{"success":false,"numberOfTests":0,"durationMillis":12}', sent)

        assert testExecutorService.executeTestSuite(
                new TestSuite(id: "5958628024516608", name: "web_prompt-tester", source: "prompt-tester", kind: "web"))
        assert sent.isEmpty()
    }

    private static TestExecutorService webExecutor(String response, List<TestEvent> sent) {
        TestExecutorService testExecutorService = new DefaultTestExecutorService()
        setField(testExecutorService, "testMetadataService", { id -> new TestMetadata(disabled: false) } as TestMetadataService)
        setField(testExecutorService, "appClientSecureHttpClient", [post: { String url, String body -> response }] as SecureHttpClient)
        setField(testExecutorService, "eventClient", [sendEvent: { String topic, TestEvent event -> sent << event; "" }] as EventClient)
        return testExecutorService
    }
}
