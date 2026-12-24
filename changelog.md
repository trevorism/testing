## 1.12.0

Use micronaut-utility-beans 3.0.3 (micronaut-security-utils 4.1.0): a request whose token arrives while a cold instance
is still loading the published key set waits for it instead of being rejected with 401. Start from a JDK AOT cache
trained at deploy time and compile with C1 only, so a cold instance is ready in about half the time without a burst of
compilation memory.

## 1.11.0

Fetch one app token per instance with micronaut-utility-beans 3.0.2 (secure-http-utils 3.4.0): concurrent callers share
it and it is refreshed a minute before it expires, instead of one token per concurrent request. Each instance accepts up
to 20 concurrent requests, up from App Engine's default of 10, so a normal page load stays on one instance instead of
starting new ones.

## 1.10.0

Upgrade to Micronaut platform 5.2.11 and Gradle 9.9.4, and run controllers on virtual threads
(`thread-selection: AUTO`), so a slow downstream call no longer holds up other requests on the instance. Libraries
aligned with the platform: micronaut-utility-beans 3.0.1. Upgraded gson 2.15.0. Acceptance tests use logback-classic
1.6.10.

## 1.9.0

Trust only auth's published key set for access tokens (micronaut-utility-beans 3.0.0): tokens signed with the former
shared HS512 key are refused, and the key set loads at startup and refreshes in the background, so requests never fetch
keys themselves.

## 1.8.0

Verify access tokens with the shared `TokenVerifier` (micronaut-utility-beans 2.3.0): RS256 tokens signed by a key in
auth's published key set are accepted alongside legacy HS512 tokens, which still need `signingKey`.

## 1.7.0

Upgrade Micronaut to 5.2.1, shadow plugin to 9.6.1, datastore-client to 4.2.1. Clean up PR environments without `pull_request_target`.

## 1.6.0

Add a monitoring endpoint via healthchecks.io. The full url is a secret stored in `apiKey`. 

## 1.5.0

Upgrade micronaut to 5.0.2; fix issue with missing test suites reporting suboptimal errors.

## 1.4.0

- Fix bug where passing web tests that take minutes to complete would still create an error entry. Only create errors when numberOfTests > 0, indicating the test actually completed with results.
- Upgrade Micronaut to 5.0.0, Gradle shadow plugin to 9.4.1, Gson to 2.14.0, App Engine plugin to 2.8.7
- Upgrade runtime to Java 25

## 1.3.0

Update dependencies, move to java 21

## 1.2.0

Send a test event which will eventually update the test suite instead of updating the test suite directly.

## 1.1.0

Support the web test type by making a POST request to https://<source>.testing.trevorism.com/test.

## 1.0.0

Update dependencies to latest versions. Add permissions to endpoints.

## 0.9.5

Fix bug when no metadata exists.

## 0.9.4

Add testing metadata functionality. Metadata can disable or mark a test suite as 'shouldFail'.
Disabled test suites will not run when invoked. Test suites marked as 'shouldFail' will run but will not create an error if they fail.

## 0.9.3

Add an error when test runs are in failing state for daily notifications.

## 0.9.2

Move the webhook to avoid conflicts with test invocation.

## 0.9.1

Move to event based updating of test suites.

## 0.9.0

Add a webhook for generic errors. Also updated micronaut and gradle dependencies.

## 0.8.0

Update to latest micronaut and datastore utils. Update calling github service.

## 0.7.1

Improve tests, logging and error handling. Require HTTPS

## 0.7.0

Update to java 17, micronaut

## 0.6.0

Remove concept of test suite details and added details into the test suite object.
Added security to the endpoints.
Schedule a check against github actions after test execution to update the test suite with additional data

## 0.5.0

Have testing invoke github actions to run tests.

## 0.4.0

Move to github actions and update dependencies

## 0.3.0

Removed jenkins specific logic from this API
