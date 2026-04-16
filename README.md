# Jenkins Shared Library

A comprehensive Jenkins shared library providing reusable pipeline steps and full CI pipeline templates for **Node.js** and **Java** projects.

## Setup

In Jenkins → **Manage Jenkins** → **Configure System** → **Global Pipeline Libraries**, add:

- **Name:** `jenkins-shared-library`
- **Default version:** `main`
- **Retrieval method:** Modern SCM → GitHub → `TomerGross/jenkins-shared-library`

---

## Quick Start

### Node.js project

```groovy
@Library('jenkins-shared-library@main') _

nodePipeline(
    appName        : 'my-service',
    dockerRegistry : 'ghcr.io',
    enableDocker   : true,
    slackChannel   : '#ci-builds'
)
```

### Java project (Maven or Gradle — auto-detected)

```groovy
@Library('jenkins-shared-library@main') _

javaPipeline(
    appName         : 'my-api',
    javaVersion     : '21',
    dockerRegistry  : 'ghcr.io',
    enableDocker    : true,
    publishArtifact : true,
    slackChannel    : '#ci-builds'
)
```

---

## Library Structure

```
jenkinsfile-shared-library/
├── vars/                        # Callable pipeline steps
│   ├── nodePipeline.groovy      # Full Node.js CI pipeline
│   ├── javaPipeline.groovy      # Full Java CI pipeline (Maven/Gradle)
│   ├── dockerBuild.groovy       # Build & push Docker image
│   ├── helmDeploy.groovy        # Deploy to Kubernetes via Helm
│   ├── sonarScan.groovy         # SonarQube static analysis
│   ├── notifySlack.groovy       # Slack notifications
│   ├── gitTag.groovy            # Semantic git tagging
│   └── releaseNotes.groovy      # Auto-generate release notes
├── src/org/company/ci/          # Reusable Groovy classes
│   ├── PipelineConfig.groovy    # Config parsing & defaults
│   ├── DockerUtils.groovy       # Image tagging & registry helpers
│   ├── GitUtils.groovy          # Branch, SHA, PR metadata
│   ├── NotificationService.groovy # Slack + email notifications
│   ├── SecurityScanner.groovy   # npm audit / Trivy / OWASP
│   └── ArtifactManager.groovy   # Nexus / Artifactory publishing
├── resources/org/company/ci/
│   ├── defaultConfig.yml        # Default config values
│   └── Dockerfile.node.template # Multi-stage Node Dockerfile
└── examples/
    ├── Jenkinsfile.node          # Example Node.js Jenkinsfile
    └── Jenkinsfile.java          # Example Java Jenkinsfile
```

---

## Configuration Reference

| Key | Default | Description |
|-----|---------|-------------|
| `appName` | **required** | Application name, used for image naming and Helm release |
| `nodeVersion` | `20` | Node.js version |
| `javaVersion` | `21` | JDK version |
| `timeoutMinutes` | `30` | Pipeline timeout |
| `enableLint` | `true` | Run ESLint (Node only) |
| `enableTests` | `true` | Run test suite |
| `enableSonar` | `false` | Run SonarQube analysis |
| `enableSecurityScan` | `true` | Run npm audit / OWASP |
| `enableDocker` | `false` | Build & push Docker image |
| `enableDeploy` | `false` | Deploy via Helm |
| `enableTagging` | `false` | Create git tags on release branches |
| `publishArtifact` | `false` | Publish JAR to Nexus/Artifactory (Java only) |
| `dockerRegistry` | `docker.io` | Container registry URL |
| `imageName` | `appName` | Docker image name |
| `namespace` | `default` | Kubernetes namespace |
| `slackChannel` | `#ci-builds` | Slack channel for notifications |
| `emailRecipients` | — | Email address(es) for failure alerts |
| `publishBranches` | `[main, master, develop]` | Branches that trigger Docker push & deploy |
| `versionBump` | `patch` | Version bump strategy: `major`, `minor`, `patch` |

---

## Required Jenkins Credentials

| Credential ID | Type | Used by |
|---|---|---|
| `docker-registry-credentials` | Username/Password | `dockerBuild` |
| `kubeconfig` | Secret file | `helmDeploy` |
| `sonar-token` | Secret text | `sonarScan` |
| `github-credentials` | Username/Password | `gitTag` |
| `nexus-credentials` | Username/Password | `ArtifactManager` |

---

## Jenkins Plugins Required

- Pipeline
- Docker Pipeline
- SonarQube Scanner
- Slack Notification
- JUnit
- JaCoCo
- OWASP Dependency-Check
- Warnings Next Generation (for ESLint)
- Email Extension
- Workspace Cleanup
