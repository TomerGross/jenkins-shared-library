package org.company.ci

class PipelineConfig implements Serializable {
    private def steps
    private Map userConfig

    private static final Map DEFAULTS = [
        // runtime
        nodeVersion      : '20',
        javaVersion      : '21',
        timeoutMinutes   : 30,
        // feature flags
        enableLint        : true,
        enableTests       : true,
        enableSonar       : true,
        enableSecurityScan: true,
        enableDocker      : true,
        enableDeploy      : false,
        enableTagging     : false,
        publishArtifact   : false,
        pushLatest        : true,
        sonarQualityGate  : true,
        // branch config
        publishBranches      : ['main', 'master', 'develop'],
        releaseBranchPattern : '^(main|master)$',
        // build args
        mavenArgs  : '',
        gradleArgs : '',
        // notification
        slackChannel : '#ci-builds',
    ]

    PipelineConfig(steps, Map userConfig) {
        this.steps      = steps
        this.userConfig = userConfig ?: [:]
    }

    Map resolve() {
        def base   = loadResourceDefaults()
        def merged = DEFAULTS + base + userConfig
        validate(merged)
        return merged
    }

    private Map loadResourceDefaults() {
        try {
            def yaml   = steps.libraryResource('org/company/ci/defaultConfig.yml')
            def result = [:]
            yaml.split('\n').each { line ->
                def m = line =~ /^(\w+)\s*:\s*(.+)$/
                if (m) result[m[0][1].trim()] = parseValue(m[0][2].trim())
            }
            return result
        } catch (e) {
            return [:]
        }
    }

    private Object parseValue(String v) {
        if (v == 'true')   return true
        if (v == 'false')  return false
        if (v.isInteger()) return v.toInteger()
        return v.replaceAll(/^['"]|['"]$/, '')
    }

    private void validate(Map cfg) {
        if (!cfg.appName) steps.error("PipelineConfig: 'appName' is required")
        if (cfg.enableDocker && !cfg.imageName && !cfg.dockerRegistry) {
            cfg.imageName = cfg.appName
        }
    }
}
