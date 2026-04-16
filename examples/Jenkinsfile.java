@Library('jenkins-shared-library@main') _

javaPipeline(
    appName           : 'my-java-api',
    javaVersion       : '21',
    imageName         : 'my-org/my-java-api',
    dockerRegistry    : 'ghcr.io',
    enableDocker      : true,
    enableDeploy      : true,
    enableSonar       : true,
    enableSecurityScan: true,
    publishArtifact   : true,
    artifactRepo      : 'nexus',
    nexusUrl          : 'https://nexus.company.org',
    slackChannel      : '#my-team-ci',
    emailRecipients   : 'team@company.org',
    publishBranches   : ['main'],
    versionBump       : 'minor'
)
