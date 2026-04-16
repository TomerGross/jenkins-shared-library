def call(Map config = [:]) {
    def docker = new org.company.ci.DockerUtils(this)
    def git    = new org.company.ci.GitUtils(this)

    def imageTag   = config.imageTag   ?: docker.imageTag(config, git)
    def dockerfile = config.dockerfile ?: 'Dockerfile'
    def context    = config.context    ?: '.'
    def registry   = config.registry   ?: config.dockerRegistry ?: 'docker.io'
    def imageName  = "${registry}/${config.imageName}:${imageTag}"
    def cacheFrom  = "${registry}/${config.imageName}:cache"

    withCredentials([usernamePassword(
        credentialsId: config.dockerCredentialsId ?: 'docker-registry-credentials',
        usernameVariable: 'DOCKER_USER',
        passwordVariable: 'DOCKER_PASS'
    )]) {
        sh "echo \$DOCKER_PASS | docker login ${registry} -u \$DOCKER_USER --password-stdin"

        sh """
            docker build \\
                --cache-from ${cacheFrom} \\
                --build-arg BUILDKIT_INLINE_CACHE=1 \\
                --build-arg BUILD_DATE=\$(date -u +%Y-%m-%dT%H:%M:%SZ) \\
                --build-arg VCS_REF=${git.shortSha()} \\
                --build-arg VERSION=${imageTag} \\
                -t ${imageName} \\
                -t ${registry}/${config.imageName}:latest \\
                -f ${dockerfile} \\
                ${context}
        """

        sh "docker push ${imageName}"
        if (config.pushLatest != false) {
            sh "docker push ${registry}/${config.imageName}:latest"
        }
        sh "docker tag ${imageName} ${cacheFrom} && docker push ${cacheFrom} || true"
    }

    echo "Docker image pushed: ${imageName}"
    return imageName
}
