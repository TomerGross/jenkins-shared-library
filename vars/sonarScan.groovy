def call(Map config = [:]) {
    def projectKey  = config.sonarProjectKey  ?: config.appName
    def sonarServer = config.sonarServerUrl   ?: 'http://sonarqube:9000'
    def extraArgs   = config.sonarExtraArgs   ?: ''
    def qualityGate = config.sonarQualityGate != false

    withCredentials([string(credentialsId: config.sonarTokenCredId ?: 'sonar-token', variable: 'SONAR_TOKEN')]) {
        withSonarQubeEnv(config.sonarEnvName ?: 'SonarQube') {
            sh """
                sonar-scanner \\
                    -Dsonar.projectKey=${projectKey} \\
                    -Dsonar.sources=src \\
                    -Dsonar.host.url=${sonarServer} \\
                    -Dsonar.login=\$SONAR_TOKEN \\
                    ${extraArgs}
            """
        }
    }

    if (qualityGate) {
        timeout(time: 5, unit: 'MINUTES') {
            def qg = waitForQualityGate()
            if (qg.status != 'OK') {
                unstable("SonarQube Quality Gate failed: ${qg.status}")
            }
        }
    }
}
