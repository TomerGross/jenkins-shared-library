def call(Map config = [:]) {
    def cfg = new org.company.ci.PipelineConfig(this, config).resolve()
    def git = new org.company.ci.GitUtils(this)
    def docker = new org.company.ci.DockerUtils(this)
    def notifier = new org.company.ci.NotificationService(this, cfg)
    def security = new org.company.ci.SecurityScanner(this, cfg)

    pipeline {
        agent {
            docker {
                image "node:${cfg.nodeVersion}-alpine"
                args '-v /var/run/docker.sock:/var/run/docker.sock'
            }
        }

        options {
            timeout(time: cfg.timeoutMinutes, unit: 'MINUTES')
            buildDiscarder(logRotator(numToKeepStr: '20'))
            disableConcurrentBuilds()
            timestamps()
        }

        environment {
            CI               = 'true'
            NODE_ENV         = 'test'
            NPM_CONFIG_CACHE = "${WORKSPACE}/.npm"
            GIT_BRANCH_NAME  = "${git.branchName()}"
            GIT_SHORT_SHA    = "${git.shortSha()}"
            IMAGE_TAG        = "${docker.imageTag(cfg, git)}"
        }

        stages {
            stage('Checkout') {
                steps {
                    script {
                        notifier.started()
                        echo "Branch: ${env.GIT_BRANCH_NAME} | SHA: ${env.GIT_SHORT_SHA}"
                    }
                }
            }

            stage('Install') {
                steps {
                    script {
                        def lockFile = fileExists('package-lock.json') ? 'package-lock.json'
                                     : fileExists('yarn.lock')         ? 'yarn.lock' : null
                        if (lockFile) {
                            cache(maxCacheSize: 256, caches: [
                                arbitraryFileCache(path: 'node_modules', cacheValidityDecidingFile: lockFile)
                            ]) {
                                sh lockFile == 'yarn.lock' ? 'yarn install --frozen-lockfile' : 'npm ci'
                            }
                        } else {
                            sh 'npm install'
                        }
                    }
                }
            }

            stage('Lint') {
                when { expression { cfg.enableLint } }
                steps {
                    sh 'npm run lint -- --format checkstyle --output-file reports/lint.xml || true'
                    recordIssues tools: [checkStyle(pattern: 'reports/lint.xml')]
                }
            }

            stage('Test') {
                when { expression { cfg.enableTests } }
                steps {
                    sh 'npm test -- --ci --coverage --coverageReporters=lcov --coverageReporters=text'
                }
                post {
                    always {
                        junit testResults: 'reports/junit.xml', allowEmptyResults: true
                        publishCoverage adapters: [istanbulCoberturaAdapter('coverage/cobertura-coverage.xml')]
                    }
                }
            }

            stage('Build') {
                steps {
                    sh "npm run build"
                }
            }

            stage('Security Scan') {
                when { expression { cfg.enableSecurityScan } }
                steps {
                    script { security.npmAudit() }
                }
            }

            stage('SonarQube') {
                when { expression { cfg.enableSonar } }
                steps { sonarScan(cfg) }
            }

            stage('Docker Build & Push') {
                when { expression { cfg.enableDocker && git.isPublishBranch(cfg) } }
                steps { dockerBuild(cfg) }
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
                cleanWs(cleanWhenAborted: true, cleanWhenFailure: false)
            }
        }
    }
}
