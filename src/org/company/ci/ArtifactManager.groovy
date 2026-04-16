package org.company.ci

class ArtifactManager implements Serializable {
    private def steps
    private Map cfg

    ArtifactManager(steps, Map cfg) {
        this.steps = steps
        this.cfg   = cfg
    }

    void publish(String artifactPath) {
        def repoType = cfg.artifactRepo ?: 'nexus'
        if (repoType == 'nexus') {
            publishToNexus(artifactPath)
        } else if (repoType == 'artifactory') {
            publishToArtifactory(artifactPath)
        } else {
            steps.archiveArtifacts artifacts: artifactPath, allowEmptyArchive: false
        }
    }

    private void publishToNexus(String path) {
        steps.withCredentials([steps.usernamePassword(
            credentialsId: cfg.nexusCredentialsId ?: 'nexus-credentials',
            usernameVariable: 'NEXUS_USER',
            passwordVariable: 'NEXUS_PASS'
        )]) {
            def url  = "${cfg.nexusUrl}/repository/${cfg.nexusRepo ?: 'maven-releases'}/"
            def file = path.split('/').last()
            steps.sh """
                curl -s -u \$NEXUS_USER:\$NEXUS_PASS \\
                    --upload-file ${path} \\
                    "${url}${cfg.groupId?.replace('.','/')}/${cfg.appName}/${cfg.version ?: 'latest'}/${file}"
            """
        }
    }

    private void publishToArtifactory(String path) {
        steps.rtUpload(
            serverId : cfg.artifactoryServerId ?: 'artifactory',
            spec     : """{"files": [{"pattern": "${path}", "target": "${cfg.artifactoryRepo ?: 'libs-release-local'}/"}]}"""
        )
    }
}
