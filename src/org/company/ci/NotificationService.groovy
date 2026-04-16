package org.company.ci

class NotificationService implements Serializable {
    private def steps
    private Map cfg

    private static final Map STATUS_COLORS = [
        SUCCESS : '#2EB67D',
        FAILURE : '#E01E5A',
        UNSTABLE: '#ECB22E',
        STARTED : '#439FE0',
        INFO    : '#439FE0',
    ]

    NotificationService(steps, Map cfg) {
        this.steps = steps
        this.cfg   = cfg
    }

    void started()  { send(status: 'STARTED',  message: 'Build started')   }
    void success()  { send(status: 'SUCCESS',  message: 'Build succeeded')  }
    void failure()  { send(status: 'FAILURE',  message: 'Build failed')     }
    void unstable() { send(status: 'UNSTABLE', message: 'Build unstable')   }

    void send(Map params) {
        def status  = params.status  ?: 'INFO'
        def message = params.message ?: ''
        def color   = STATUS_COLORS[status] ?: STATUS_COLORS.INFO
        def text    = buildMessage(status, message)

        if (cfg.slackChannel) {
            try {
                steps.slackSend(channel: cfg.slackChannel, color: color, message: text)
            } catch (e) {
                steps.echo "Slack notification failed: ${e.message}"
            }
        }

        if (cfg.emailRecipients && status in ['FAILURE', 'UNSTABLE']) {
            try {
                steps.emailext(
                    to      : cfg.emailRecipients,
                    subject : "[${status}] ${steps.env.JOB_NAME} #${steps.env.BUILD_NUMBER}",
                    body    : text
                )
            } catch (e) {
                steps.echo "Email notification failed: ${e.message}"
            }
        }
    }

    private String buildMessage(String status, String message) {
        return [
            "*[${status}]* ${cfg.appName ?: steps.env.JOB_NAME}",
            "Branch: `${steps.env.GIT_BRANCH_NAME ?: 'unknown'}`",
            "Build: <${steps.env.BUILD_URL}|#${steps.env.BUILD_NUMBER}>",
            message ? "_${message}_" : ''
        ].findAll { it }.join(' | ')
    }
}
