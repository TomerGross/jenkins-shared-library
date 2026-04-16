package org.company.ci

class DockerUtils implements Serializable {
    private def steps

    DockerUtils(steps) { this.steps = steps }

    String imageTag(Map cfg, GitUtils git) {
        def branch  = git.branchName().replaceAll(/[^a-zA-Z0-9._-]/, '-')
        def sha     = git.shortSha()
        def version = cfg.version ?: ''

        if (version) return version
        if (branch ==~ /^(main|master)$/) return "${cfg.semver ?: '0.1.0'}-${sha}"
        return "${branch}-${sha}"
    }

    String fullImageName(Map cfg, String tag) {
        def registry  = cfg.dockerRegistry ?: 'docker.io'
        def imageName = cfg.imageName ?: cfg.appName
        return "${registry}/${imageName}:${tag}"
    }

    void loginToRegistry(Map cfg) {
        steps.withCredentials([steps.usernamePassword(
            credentialsId: cfg.dockerCredentialsId ?: 'docker-registry-credentials',
            usernameVariable: 'DOCKER_USER',
            passwordVariable: 'DOCKER_PASS'
        )]) {
            def registry = cfg.dockerRegistry ?: 'docker.io'
            steps.sh "echo \$DOCKER_PASS | docker login ${registry} -u \$DOCKER_USER --password-stdin"
        }
    }

    void tagAndPush(String source, String target) {
        steps.sh "docker tag ${source} ${target} && docker push ${target}"
    }
}
