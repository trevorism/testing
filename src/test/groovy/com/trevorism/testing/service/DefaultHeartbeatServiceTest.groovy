package com.trevorism.testing.service

import com.trevorism.http.HttpClient
import com.trevorism.testing.model.TestSuite
import org.junit.jupiter.api.Test

import java.time.Instant
import java.time.temporal.ChronoUnit

class DefaultHeartbeatServiceTest {

    private List<String> pingedUrls = []

    @Test
    void testFreshSuitesAreFresh() {
        assert createService(allMonitoredSuites(hoursAgo(100))).checkSuiteHealth()
    }

    @Test
    void testSuiteAtTheEdgeOfTheWindowIsFresh() {
        assert createService(allMonitoredSuites(hoursAgo(191))).checkSuiteHealth()
    }

    @Test
    void testStaleSuiteIsNotFresh() {
        List<TestSuite> suites = allMonitoredSuites(hoursAgo(100))
        suites.last().lastRunDate = hoursAgo(400)

        assert !createService(suites).checkSuiteHealth()
    }

    @Test
    void testSuiteWithoutRunDateIsNotFresh() {
        List<TestSuite> suites = allMonitoredSuites(hoursAgo(100))
        suites.first().lastRunDate = null

        assert !createService(suites).checkSuiteHealth()
    }

    @Test
    void testUnregisteredMonitoredSuiteIsNotFresh() {
        List<TestSuite> suites = allMonitoredSuites(hoursAgo(100))
        suites.remove(0)

        assert !createService(suites).checkSuiteHealth()
    }

    @Test
    void testUnmonitoredSuitesAreIgnored() {
        List<TestSuite> suites = allMonitoredSuites(hoursAgo(100))
        suites << new TestSuite(name: "unit_testing", kind: "unit", lastRunDate: hoursAgo(5000), lastRunSuccess: false)

        assert createService(suites).checkSuiteHealth()
    }

    @Test
    void testFreshButFailingSuiteIsNotHealthy() {
        List<TestSuite> suites = allMonitoredSuites(hoursAgo(1))
        suites.last().lastRunSuccess = false

        assert !createService(suites).checkSuiteHealth()
    }

    @Test
    void testFailingSuitePingsFailure() {
        List<TestSuite> suites = allMonitoredSuites(hoursAgo(1))
        suites.first().lastRunSuccess = false

        createService(suites).checkSuiteHealth()

        assert pingedUrls == ["https://ping.invalid/uuid/fail"]
    }

    @Test
    void testEverySuiteMustPassNotJustOne() {
        List<TestSuite> suites = allMonitoredSuites(hoursAgo(1))
        suites.each { it.lastRunSuccess = false }
        suites.first().lastRunSuccess = true

        assert !createService(suites).checkSuiteHealth()
    }

    @Test
    void testFreshSuitesPingSuccess() {
        createService(allMonitoredSuites(hoursAgo(100))).checkSuiteHealth()

        assert pingedUrls == ["https://ping.invalid/uuid"]
    }

    @Test
    void testStaleSuitesPingFailure() {
        List<TestSuite> suites = allMonitoredSuites(hoursAgo(100))
        suites.last().lastRunDate = hoursAgo(400)

        createService(suites).checkSuiteHealth()

        assert pingedUrls == ["https://ping.invalid/uuid/fail"]
    }

    @Test
    void testUnconfiguredPingUrlIsSkipped() {
        DefaultHeartbeatService service = createService(allMonitoredSuites(hoursAgo(100)))
        service.@pingUrl = null

        assert service.checkSuiteHealth()
        assert pingedUrls.isEmpty()
    }

    @Test
    void testFailedPingDoesNotThrow() {
        DefaultHeartbeatService service = createService(allMonitoredSuites(hoursAgo(100)))
        service.@httpClient = [get: { String url -> throw new RuntimeException("unreachable") }] as HttpClient

        assert service.checkSuiteHealth()
    }

    private DefaultHeartbeatService createService(List<TestSuite> suites) {
        DefaultHeartbeatService service = new DefaultHeartbeatService([list: { suites }] as TestSuiteService)
        service.@pingUrl = "https://ping.invalid/uuid"
        service.@httpClient = [get: { String url -> pingedUrls << url; "OK" }] as HttpClient
        return service
    }

    private static List<TestSuite> allMonitoredSuites(Date lastRunDate) {
        DefaultHeartbeatService.MONITORED_SUITE_NAMES.collect {
            new TestSuite(name: it, kind: "web", source: it, lastRunDate: lastRunDate, lastRunSuccess: true)
        }
    }

    private static Date hoursAgo(int hours) {
        Date.from(Instant.now().minus(hours, ChronoUnit.HOURS))
    }
}
