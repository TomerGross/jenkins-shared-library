def call(Map config = [:]) {
    def svc = new org.company.ci.NotificationService(this, config)
    svc.send(
        status: config.status ?: 'INFO',
        message: config.message ?: '',
        color: config.color ?: '#439FE0'
    )
}
