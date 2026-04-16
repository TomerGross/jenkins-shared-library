package org.company.ci

class SecurityScanner implements Serializable {
    private def steps
    private Map cfg

    SecurityScanner(steps, Map cfg) {
        this.steps = steps
        this.cfg   = cfg
    }

    void npmAudit() {
        steps.sh """
            npm audit --audit-level=${cfg.npmAuditLevel ?: 'high'} \\
                      --json > reports/npm-audit.json || true
        """
        steps.archiveArtifacts artifacts: 'reports/npm-audit.json', allowEmptyArchive: true
    }

    void trivyScan(String imageName) {
        steps.sh """
            trivy image \\
                --exit-code ${cfg.trivyFailOnCritical ? '1' : '0'} \\
                --severity ${cfg.trivySeverity ?: 'HIGH,CRITICAL'} \\
                --format template \\
                --template "@/contrib/junit.tpl" \\
                -o reports/trivy.xml \\
                ${imageName} || true
        """
        steps.junit testResults: 'reports/trivy.xml', allowEmptyResults: true
    }

    void owaspDependencyCheck() {
        steps.dependencyCheck(
            additionalArguments: "--scan . --format XML --out reports/ ${cfg.owaspArgs ?: ''}",
            odcInstallation: cfg.owaspInstallation ?: 'OWASP-Dependency-Check'
        )
        steps.dependencyCheckPublisher(
            pattern: 'reports/dependency-check-report.xml',
            failedTotalCritical: cfg.owaspFailCritical ?: 5
        )
    }
}
