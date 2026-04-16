def call(Map config = [:]) {
    def cfg = new org.company.ci.PipelineConfig(this, config).resolve()
    def git = new org.company.ci.GitUtils(this)
    def docker = new org.company.ci.DockerUtils(this)
    def notifier = new org.company.ci.NotificationService(this, cfg)
    def security = new org.company.ci.SecurityScanner(this, cfg)
    def artifacts = new org.company.ci.ArtifactManager(this, cfg)

    def isMaven  = fileExists('pom.xml')
    def isGradle = fileExists('build.gradle') || fileExists('build.gradle.kts')

    pipeline {
        agent {
            docker {
                image "eclipse-temurin:${cfg.javaVersion}-jdk-alpine"
                args '-v /var/run/docker.sock:/var/run/docker.sock -v $HOME/.m2:/root/.m2'
            }
        }

        options {
            timeout(time: cfg.timeoutMinutes, unit: 'MINUTES')
            buildDiscarder(logRotator(numToKeepStr: '20'))
            disableConcurrentBuilds()
            timestamps()
        }

        environment {
            GIT_BRANCH_NAME = "${git.branchName()}"
            GIT_SHORT_SHA   = "${git.shortSha()}"
            IMAGE_TAG       = "${docker.imageTag(cfg, git)}"
            MAVEN_OPTS      = '-Xmx1024m -XX:+TieredCompilation -XX:TieredStopAtLevel=1'
        }

        stages {
            stage('Checkout') {
                steps {
                    script { notifier.started() }
                }
            }

            stage('Validate') {
                steps {
                    script {
                        if (!isMaven && !isGradle) {
                            error("No pom.xml or build.gradle found. Cannot build Java project.")
                        }
                        echo "Build tool: ${isMaven ? 'Maven' : 'Gradle'} | Java: ${cfg.javaVersion}"
                    }
                }
            }

            stage('Build & Test') {
                steps {
                    script {
                        if (isMaven) {
                            sh """
                                mvn -B clean verify \\
                                    -Dmaven.test.failure.ignore=true \\
                                    -Dsurefire.reportsDirectory=target/surefire-reports \\
                                    ${cfg.mavenArgs}
                            """
                        } else {
                            sh "./gradlew clean test build ${cfg.gradleArgs} --no-daemon"
                        }
                    }
                }
                post {
                    always {
                        junit testResults: isMaven
                            ? 'target/surefire-reports/**/*.xml'
                            : 'build/test-results/**/*.xml',
                            allowEmptyResults: true
                        jacoco(
                            execPattern: isMaven ? 'target/jacoco.exec' : 'build/jacoco/test.exec',
                            classPattern: isMaven ? 'target/classes'    : 'build/classes',
                            sourcePattern: 'src/main/java'
                        )
                    }
                }
            }

            stage('Code Quality') {
                parallel {
                    stage('SonarQube') {
                        when { expression { cfg.enableSonar } }
                        steps { sonarScan(cfg) }
                    }
                    stage('OWASP Dependency Check') {
                        when { expression { cfg.enableSecurityScan } }
                        steps {
                            script { security.owaspDependencyCheck() }
                        }
                    }
                }
            }

            stage('Package') {
                steps {
                    script {
                        def artifact = isMaven
                            ? sh(script: 'mvn -B help:evaluate -Dexpression=project.build.finalName -q -DforceStdout', returnStdout: true).trim()
                            : cfg.artifactName
                        env.ARTIFACT_PATH = isMaven
                            ? "target/${artifact}.jar"
                            : "build/libs/${artifact}.jar"
                        echo "Artifact: ${env.ARTIFACT_PATH}"
                    }
                }
            }

            stage('Publish Artifact') {
                when { expression { cfg.publishArtifact && git.isPublishBranch(cfg) } }
                steps {
                    script { artifacts.publish(env.ARTIFACT_PATH) }
                }
            }

            stage('Docker Build & Push') {
                when { expression { cfg.enableDocker && git.isPublishBranch(cfg) } }
                steps { dockerBuild(cfg + [artifactPath: env.ARTIFACT_PATH]) }
            }

            stage('Deploy') {
                when { expression { cfg.enableDeploy && git.isPublishBranch(cfg) } }
                steps {
                    script {
                        helmDeploy(cfg + [imageTag: env.IMAGE_TAG])
                    }
                }
            }

            stage('Tag Release') {
                when {
                    allOf {
                        expression { cfg.enableTagging }
                        branch pattern: cfg.releaseBranchPattern, comparator: 'REGEXP'
                    }
                }
                steps { gitTag(cfg) }
            }
        }

        post {
            success  { notifier.success() }
            failure  { notifier.failure() }
            unstable { notifier.unstable() }
            always   {
                archiveArtifacts artifacts: '**/*.jar', allowEmptyArchive: true
                cleanWs(cleanWhenAborted: true, cleanWhenFailure: false)
            }
        }
    }
}
