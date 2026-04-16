def call(Map config = [:]) {
    def namespace   = config.namespace       ?: 'default'
    def releaseName = config.helmRelease     ?: config.appName
    def chartPath   = config.helmChart       ?: "charts/${config.appName}"
    def valuesFile  = config.helmValuesFile  ?: "helm/values-${config.environment ?: 'dev'}.yaml"
    def imageTag    = config.imageTag        ?: 'latest'
    def kubeContext = config.kubeContext     ?: ''
    def timeout     = config.helmTimeout     ?: '5m'

    def ctxFlag = kubeContext ? "--kube-context ${kubeContext}" : ''

    withCredentials([file(credentialsId: config.kubeCredentialsId ?: 'kubeconfig', variable: 'KUBECONFIG')]) {
        sh "helm dependency update ${chartPath} || true"

        sh """
            helm upgrade --install ${releaseName} ${chartPath} \\
                ${ctxFlag} \\
                --namespace ${namespace} \\
                --create-namespace \\
                --values ${valuesFile} \\
                --set image.tag=${imageTag} \\
                --set app.version=${imageTag} \\
                --set deployment.timestamp=\$(date +%s) \\
                --timeout ${timeout} \\
                --wait \\
                --atomic
        """

        sh "helm status ${releaseName} --namespace ${namespace} ${ctxFlag}"
    }
}
