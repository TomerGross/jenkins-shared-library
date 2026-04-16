def call(Map config = [:]) {
    def git      = new org.company.ci.GitUtils(this)
    def fromTag  = config.fromTag ?: git.latestTag()
    def toRef    = config.toRef   ?: 'HEAD'

    def commits = sh(
        script: "git log ${fromTag}..${toRef} --pretty=format:'%h|%s|%an|%ad' --date=short",
        returnStdout: true
    ).trim()

    def notes = ['## Release Notes', '']
    def categories = [features: [], fixes: [], chores: [], other: []]

    commits.split('\n').each { line ->
        def parts = line.split('\\|')
        if (parts.size() < 2) return
        def sha = parts[0]; def subject = parts[1]
        if      (subject =~ /^feat(\(.+\))?:/)  categories.features << "- ${subject} (${sha})"
        else if (subject =~ /^fix(\(.+\))?:/)   categories.fixes    << "- ${subject} (${sha})"
        else if (subject =~ /^chore(\(.+\))?:/) categories.chores   << "- ${subject} (${sha})"
        else                                    categories.other    << "- ${subject} (${sha})"
    }

    if (categories.features) { notes += ['### Features', ''] + categories.features + [''] }
    if (categories.fixes)    { notes += ['### Bug Fixes', ''] + categories.fixes    + [''] }
    if (categories.chores)   { notes += ['### Chores', '']   + categories.chores   + [''] }
    if (categories.other)    { notes += ['### Other', '']    + categories.other    + [''] }

    def content = notes.join('\n')
    writeFile file: 'RELEASE_NOTES.md', text: content
    archiveArtifacts artifacts: 'RELEASE_NOTES.md'
    return content
}
