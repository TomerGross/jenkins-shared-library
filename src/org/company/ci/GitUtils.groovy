package org.company.ci

class GitUtils implements Serializable {
    private def steps

    GitUtils(steps) { this.steps = steps }

    String branchName() {
        def name = steps.env.BRANCH_NAME
            ?: steps.sh(script: 'git rev-parse --abbrev-ref HEAD', returnStdout: true).trim()
        return name?.replaceAll('origin/', '')
    }

    String shortSha() {
        return steps.sh(script: 'git rev-parse --short=8 HEAD', returnStdout: true).trim()
    }

    String fullSha() {
        return steps.sh(script: 'git rev-parse HEAD', returnStdout: true).trim()
    }

    String latestTag() {
        return steps.sh(
            script: 'git describe --tags --abbrev=0 2>/dev/null || echo "v0.0.0"',
            returnStdout: true
        ).trim()
    }

    boolean isPublishBranch(Map cfg) {
        def branch = branchName()
        def publishBranches = cfg.publishBranches ?: ['main', 'master', 'develop']
        return publishBranches.contains(branch)
    }

    boolean isPullRequest() {
        return steps.env.CHANGE_ID != null
    }

    String nextVersion(Map cfg) {
        def current = latestTag().replaceFirst('^v', '')
        def parts   = current.tokenize('.')
        def major   = (parts[0] ?: '0').toInteger()
        def minor   = (parts[1] ?: '0').toInteger()
        def patch   = (parts[2] ?: '0').toInteger()

        switch (cfg.versionBump ?: 'patch') {
            case 'major': return "${major + 1}.0.0"
            case 'minor': return "${major}.${minor + 1}.0"
            default:      return "${major}.${minor}.${patch + 1}"
        }
    }

    String prTitle() {
        return steps.env.CHANGE_TITLE ?: ''
    }
}
