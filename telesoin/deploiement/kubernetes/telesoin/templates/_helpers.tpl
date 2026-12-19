{{/*
Étiquettes communes et sélecteurs. Les noms sont fixes (voir values.yaml) : « composant » distingue les pods.
*/}}
{{- define "telesoin.etiquettes" -}}
app.kubernetes.io/name: telesoin
app.kubernetes.io/instance: {{ .racine.Release.Name }}
app.kubernetes.io/part-of: telesoin
app.kubernetes.io/managed-by: {{ .racine.Release.Service }}
app.kubernetes.io/version: {{ .racine.Values.version | quote }}
app.kubernetes.io/component: {{ .composant }}
helm.sh/chart: {{ printf "%s-%s" .racine.Chart.Name .racine.Chart.Version }}
{{- end }}

{{- define "telesoin.selecteur" -}}
app.kubernetes.io/name: telesoin
app.kubernetes.io/instance: {{ .racine.Release.Name }}
app.kubernetes.io/component: {{ .composant }}
{{- end }}

{{/*
Adresse d'une image : registre facultatif, dépôt, puis empreinte (sha256:…) si elle est donnée, sinon étiquette.
L'empreinte est ce que la chaîne de livraison promeut d'un palier à l'autre (ADR-0162) : une étiquette se déplace.
Arguments : (list $ .Values.images.x).
*/}}
{{- define "telesoin.image" -}}
{{- $racine := index . 0 -}}
{{- $image := index . 1 -}}
{{- $suffixe := printf ":%s" $image.etiquette -}}
{{- if $image.empreinte -}}
{{- if not (regexMatch "^sha256:[0-9a-f]{64}$" $image.empreinte) -}}
{{- fail (printf "images.*.empreinte doit être sha256:<64 hexadécimaux>, non « %s »" $image.empreinte) -}}
{{- end -}}
{{- $suffixe = printf "@%s" $image.empreinte -}}
{{- end -}}
{{- if $racine.Values.images.registre -}}
{{ printf "%s/%s%s" $racine.Values.images.registre $image.depot $suffixe }}
{{- else -}}
{{ printf "%s%s" $image.depot $suffixe }}
{{- end -}}
{{- end }}

{{/* Pod Security « restricted » au niveau du pod. Argument : l'identifiant numérique du compte de l'image. */}}
{{- define "telesoin.securitePod" -}}
runAsNonRoot: true
runAsUser: {{ . }}
runAsGroup: {{ . }}
fsGroup: {{ . }}
seccompProfile:
  type: RuntimeDefault
{{- end }}

{{/* Pod Security « restricted » au niveau du conteneur : système de fichiers en lecture seule, capacités retirées. */}}
{{- define "telesoin.securiteConteneur" -}}
allowPrivilegeEscalation: false
readOnlyRootFilesystem: true
runAsNonRoot: true
capabilities:
  drop: ["ALL"]
seccompProfile:
  type: RuntimeDefault
{{- end }}

{{- define "telesoin.keyvault" -}}
{{- eq .Values.secrets.fournisseur "keyvault" -}}
{{- end }}

{{/*
Volume du pilote CSI (Key Vault) d'un pod : sa présence déclenche la synchronisation du secret Kubernetes que le pod
lit. Arguments : dict racine, classe (nom de la SecretProviderClass).
*/}}
{{- define "telesoin.volumeCsi" -}}
{{- if eq .racine.Values.secrets.fournisseur "keyvault" }}
- name: coffre-de-secrets
  csi:
    driver: secrets-store.csi.k8s.io
    readOnly: true
    volumeAttributes:
      secretProviderClass: {{ .classe }}
{{- end }}
{{- end }}

{{- define "telesoin.montageCsi" -}}
{{- if eq .Values.secrets.fournisseur "keyvault" }}
- name: coffre-de-secrets
  mountPath: /mnt/coffre-de-secrets
  readOnly: true
{{- end }}
{{- end }}

{{/*
Relais TLS d'un service interne (Devis 16.9, ADR-0131), en conteneur voisin : même espace réseau que le service, qui
n'écoute que sur la boucle locale. Configuration identique au docker-compose (files/, comparé à outils/tls par
outils/kubernetes/verifier-le-chart.sh). Arguments : dict racine, port, amont, sonde (commande de disponibilité), et
csi (faux : le pod ne monte pas le Key Vault des services — l'API, qui a sa propre identité, ADR-0277).
*/}}
{{- define "telesoin.relaisTls" -}}
- name: relais-tls
  image: {{ include "telesoin.image" (list .racine .racine.Values.images.relaisTls) }}
  imagePullPolicy: {{ .racine.Values.images.politiqueDeTirage }}
  securityContext:
    {{- include "telesoin.securiteConteneur" . | nindent 4 }}
    runAsUser: 101
    runAsGroup: 101
  env:
    - { name: TELESOIN_TLS_SERVICE_PORT, value: {{ .port | quote }} }
    - { name: TELESOIN_TLS_SERVICE_AMONT, value: {{ .amont | quote }} }
  ports:
    - { name: tls, containerPort: {{ .port }}, protocol: TCP }
  readinessProbe:
    exec:
      command: ["sh", "-c", {{ .sonde | quote }}]
    periodSeconds: 10
    failureThreshold: 3
  livenessProbe:
    tcpSocket: { port: {{ .port }} }
    periodSeconds: 20
  resources:
    requests: { cpu: 10m, memory: 16Mi }
    limits: { memory: 64Mi }
  volumeMounts:
    - { name: relais-tls-configuration, mountPath: /etc/nginx/nginx.conf, subPath: nginx.conf, readOnly: true }
    - { name: relais-tls-configuration, mountPath: /etc/nginx/templates/service.conf.stream-template, subPath: service.conf.stream-template, readOnly: true }
    - { name: relais-tls-flux, mountPath: /etc/nginx/stream-conf.d }
    - { name: relais-tls-temporaire, mountPath: /tmp }
    - { name: certificats-internes, mountPath: /certificats, readOnly: true }
    {{- if or (not (hasKey . "csi")) .csi }}
    {{- include "telesoin.montageCsi" .racine | nindent 4 }}
    {{- end }}
{{- end }}

{{/*
Volumes du relais TLS sans le Key Vault des services : le certificat interne est lu dans le secret Kubernetes que
synchronise la classe du pod lui-même. Pour un pod qui a sa propre identité (l'API, classe telesoin-api).
*/}}
{{- define "telesoin.volumesRelaisTlsSansCsi" -}}
- name: relais-tls-configuration
  configMap:
    name: relais-tls-de-service
- name: relais-tls-flux
  emptyDir: { sizeLimit: 1Mi }
- name: relais-tls-temporaire
  emptyDir: { sizeLimit: 16Mi }
- name: certificats-internes
  secret:
    secretName: {{ .Values.secrets.noms.certificatsInternes }}
    defaultMode: 0440
{{- end }}

{{- define "telesoin.volumesRelaisTls" -}}
{{ include "telesoin.volumesRelaisTlsSansCsi" . }}
{{- include "telesoin.volumeCsi" (dict "racine" . "classe" "telesoin-services") }}
{{- end }}

{{/* Répartition sur les zones et les nœuds. Arguments : dict racine, composant, regle (DoNotSchedule | ScheduleAnyway). */}}
{{- define "telesoin.repartition" -}}
topologySpreadConstraints:
  - maxSkew: 1
    topologyKey: topology.kubernetes.io/zone
    whenUnsatisfiable: {{ .regle }}
    labelSelector:
      matchLabels:
        {{- include "telesoin.selecteur" . | nindent 8 }}
  - maxSkew: 1
    topologyKey: kubernetes.io/hostname
    whenUnsatisfiable: ScheduleAnyway
    labelSelector:
      matchLabels:
        {{- include "telesoin.selecteur" . | nindent 8 }}
affinity:
  podAntiAffinity:
    preferredDuringSchedulingIgnoredDuringExecution:
      - weight: 100
        podAffinityTerm:
          topologyKey: topology.kubernetes.io/zone
          labelSelector:
            matchLabels:
              {{- include "telesoin.selecteur" . | nindent 14 }}
{{- end }}

{{/* Autorité de la base dans les pods qui la joignent (verify-full, ADR-0116) : /certificats-base/ca.crt. */}}
{{- define "telesoin.urlJdbc" -}}
{{- $hote := required "base.hote est requis : nom du serveur PostgreSQL (Flexible Server)" .Values.base.hote -}}
jdbc:postgresql://{{ $hote }}:{{ .Values.base.port }}/{{ .Values.base.nom }}?sslmode=verify-full&sslrootcert=/certificats-base/ca.crt
{{- end }}

{{/*
Volume de l'autorité de la base : le ConfigMap rendu de base.autoritePem, ou à défaut le ca.crt d'un secret (grappe
locale). Arguments : dict racine, configMap (nom), secret (nom).
*/}}
{{- define "telesoin.volumeAutoriteBase" -}}
- name: base-autorite
  {{- if .racine.Values.base.autoritePem }}
  configMap:
    name: {{ .configMap }}
  {{- else }}
  secret:
    secretName: {{ .secret }}
    defaultMode: 0440
    items:
      - { key: ca.crt, path: ca.crt }
  {{- end }}
{{- end }}

{{/* Sortie vers le DNS de la grappe (CoreDNS, k8s-app=kube-dns sur AKS comme sur k3s). */}}
{{- define "telesoin.sortieDns" -}}
- to:
    - namespaceSelector:
        matchLabels: { kubernetes.io/metadata.name: kube-system }
      podSelector:
        matchLabels: { k8s-app: kube-dns }
  ports:
    - { protocol: UDP, port: 53 }
    - { protocol: TCP, port: 53 }
{{- end }}

{{/*
Redis du serveur média en grappe (ADR-0210) : celui du chart (« redis-media », grappe locale et démonstration), ou
l'adresse désignée (Azure Cache for Redis en production, ⛔ abonnement).
*/}}
{{- define "telesoin.adresseRedisMedia" -}}
{{- if .Values.media.grappe.redis.interne -}}
redis-media:6379
{{- else -}}
{{- .Values.media.grappe.redis.adresse -}}
{{- end -}}
{{- end }}
