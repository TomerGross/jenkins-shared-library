def call(Map config = [:]) {
    def git     = new org.company.ci.GitUtils(this)
    def version = config.version ?: git.nextVersion(config)
    def message = config.tagMessage ?: "Release ${version}"

    withCredentials([usernamePassword(
        credentialsId: config.gitCredentialsId ?: 'github-credentials',
        usernameVariable: 'GIT_USER',
        passwordVariable: 'GIT_TOKEN'
    )]) {
        sh """
            git config user.email "ci@company.org"
            git config user.name  "CI Bot"
            git tag -a "v${version}" -m "${message}"
            git push https://\$GIT_USER:\$GIT_TOKEN@\$(git remote get-url origin | sed 's|https://||') "v${version}"
        """
    }

    echo "Tagged release: v${version}"
    return "v${version}"
}
