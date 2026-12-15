// Déploiement d'un palier sur l'hôte OVH (Docker Compose, profil « auto-heberge », ADR-0161, ADR-0162).
//
// Le poste de l'orchestrateur pilote l'hôte par SSH (clé de l'environnement, empreinte d'hôte épinglée), une commande
// à la fois : la décision (sauvegarde, santé, retour arrière) se prend ici, essayée, et non dans un script distant.
// Disposition sur l'hôte, un dossier par palier (hypothèse documentée, doc 05 § 6) :
//
//   ~/<racine>/.env                   secrets du palier, produits SUR l'hôte (deploiement/ovh/preparer-le-palier.sh)
//   ~/<racine>/.env.livraison         images promues (empreintes) et version — rien de secret
//   ~/<racine>/versions/<v>-<h>/      fichiers de composition de chaque livraison
//   ~/<racine>/courante               lien vers la livraison active; courante.precedente : la précédente
//   ~/<racine>/surcharge.yml          facultatif : composition propre à l'hôte, empilée en dernier à chaque livraison
//   ~/<racine>/sauvegardes/           vidage pg_dump pris avant chaque mise à jour, dès que la base tourne
//
// Interdits, vérifiés par les essais : « down -v » et toute suppression de volume — ils effaceraient le coffre de clés.

import { ACTIONS, deciderLeRetourArriere } from './retour-arriere.mjs';

const RACINE = /^(?!.*\.\.)[A-Za-z0-9._-]+(\/[A-Za-z0-9._-]+)*$/;
const PROJET = /^[a-z0-9][a-z0-9_-]{0,62}$/;
const CONTENEUR = /^[A-Za-z0-9][A-Za-z0-9_.-]{0,127}$/;
const REGISTRE = /^[a-z0-9.-]+(:\d+)?$/;
const HORODATAGE = /^\d{14}$/;
const SERVICES_SURVEILLES = ['api', 'ui'];
const LIVRAISONS_GARDEES = 3;

function exiger(motif, valeur, nom) {
  if (!motif.test(valeur ?? '')) throw new Error(`OVH : ${nom} invalide « ${valeur ?? ''} »`);
  return valeur;
}

export function contenuDeLaLivraison(manifeste) {
  const variables = manifeste.images.map((i) => `TELESOIN_IMAGE_${i.nom.toUpperCase()}=${i.reference}`);
  return `${[...variables, `TELESOIN_VERSION=${manifeste.version}`].join('\n')}\n`;
}

export class CommandesOvh {
  constructor({ racine, projet, nginx }) {
    this.racine = exiger(RACINE, racine, 'racine');
    this.projet = exiger(PROJET, projet, 'nom de projet Compose');
    this.nginx = nginx ? exiger(CONTENEUR, nginx, 'conteneur nginx') : '';
  }

  compose() {
    const r = this.racine;
    // Posée par l'exploitant (VHP, vague 4, ADR-0271) : sans cette reprise, la livraison suivante débrancherait, sans
    // rien dire, ce que l'hôte a en plus.
    const surcharge = `$(test -f ${r}/surcharge.yml && echo "-f ${r}/surcharge.yml")`;
    return [`docker compose -p ${this.projet} --project-directory ${r}/courante`,
      `--env-file ${r}/.env --env-file ${r}/.env.livraison`,
      `-f ${r}/courante/docker-compose.yml -f ${r}/courante/deploiement/ovh/docker-compose.production.yml`,
      `-f ${r}/courante/deploiement/ovh/docker-compose.livraison.yml ${surcharge} --profile auto-heberge`].join(' ');
  }

  preparation() {
    const r = this.racine;
    return `test -f ${r}/.env || { echo "palier non préparé : ${r}/.env absent (deploiement/ovh/preparer-le-palier.sh)" >&2; exit 3; }; mkdir -p ${r}/versions ${r}/sauvegardes`;
  }

  depotDuPaquet(dossier) {
    return `mkdir -p ${this.racine}/versions/${dossier} && tar -xzf - -C ${this.racine}/versions/${dossier} --strip-components=1`;
  }

  connexionAuRegistre(registre, utilisateur) {
    return `docker login ${exiger(REGISTRE, registre, 'registre')} -u ${exiger(/^[A-Za-z0-9._@-]+$/, utilisateur, 'utilisateur du registre')} --password-stdin`;
  }

  tirage(manifeste) {
    return manifeste.images.map((i) => `docker pull ${i.reference}`).join(' && ');
  }

  deconnexion(registre) {
    return `docker logout ${exiger(REGISTRE, registre, 'registre')}`;
  }

  versionPrecedente() {
    return `test -L ${this.racine}/courante && test -f ${this.racine}/.env.livraison && readlink ${this.racine}/courante`;
  }

  // Par les étiquettes de Compose, et non par les fichiers de la livraison : la base d'un serveur mis en place à la
  // main (avant la chaîne) est sauvegardée aussi, dès la première livraison.
  sauvegarde(fichier) {
    const cible = `${this.racine}/sauvegardes/${fichier}`;
    const base = `docker ps -q --filter label=com.docker.compose.project=${this.projet} --filter label=com.docker.compose.service=base`;
    return `conteneur="$(${base})"; if [ -n "$conteneur" ]; then docker exec "$conteneur" sh -c 'pg_dump -U "$POSTGRES_USER" -d "$POSTGRES_DB" -Fc' > ${cible} && test -s ${cible}; fi`;
  }

  memoriserLaVersionCourante() {
    const r = this.racine;
    return `cp ${r}/.env.livraison ${r}/.env.livraison.precedente && readlink ${r}/courante > ${r}/courante.precedente`;
  }

  activation(dossier) {
    const r = this.racine;
    return `umask 077 && cat > ${r}/.env.livraison && ln -sfn versions/${dossier} ${r}/courante`;
  }

  retablissement() {
    const r = this.racine;
    return `cp ${r}/.env.livraison.precedente ${r}/.env.livraison && ln -sfn "$(cat ${r}/courante.precedente)" ${r}/courante`;
  }

  demarrage() {
    return `${this.compose()} up -d --no-build --remove-orphans`;
  }

  etat(service) {
    return `${this.compose()} ps -q ${service} | xargs -r docker inspect -f '{{if .State.Health}}{{.State.Health.Status}}{{else}}{{.State.Status}}{{end}}'`;
  }

  rechargementDuRelais() {
    return this.nginx ? `docker exec ${this.nginx} nginx -t && docker exec ${this.nginx} nginx -s reload` : '';
  }

  menage() {
    return `ls -1dt ${this.racine}/versions/*/ | tail -n +${LIVRAISONS_GARDEES + 1} | xargs -r rm -rf`;
  }

  // Chaque livraison tire quatre images (≈ 1,3 Go) : sans ménage, le disque de l'hôte partagé se remplit (97 % le
  // 2026-12-10). Ne retire que les images des dépôts de Télésoin qu'aucune livraison courante ou précédente d'AUCUN
  // palier de l'hôte ne désigne; « docker rmi » sans -f refuse en plus toute image encore employée. Une liste vide
  // (rien de lisible) ne retire rien : la garde est explicite, car « grep -vxF '' » laisserait TOUT passer.
  menageDesImages(manifeste) {
    const depots = [...new Set(manifeste.images.map((i) => `${i.registre}/${i.depot}`))].join(' ');
    const designees = `cat */.env.livraison */.env.livraison.precedente 2>/dev/null | sed -n 's/^TELESOIN_IMAGE_[A-Z_]*=//p'`;
    return `garder="$(${designees} | xargs -r docker image inspect -f '{{.Id}}' 2>/dev/null | sort -u)"; `
      + `if [ -n "$garder" ]; then for depot in ${depots}; do docker images --no-trunc -q "$depot" | sort -u | grep -vxF "$garder" `
      + '| xargs -r docker rmi >/dev/null 2>&1; done; fi; true';
  }
}

export class DeploiementOvh {
  #distant;
  #attendre;
  #journal;

  constructor({ distant, attendre, journal = () => {}, essaisDeSante = 60, pauseMs = 10_000 }) {
    this.#distant = distant;
    this.#attendre = attendre;
    this.#journal = journal;
    this.essaisDeSante = essaisDeSante;
    this.pauseMs = pauseMs;
  }

  #executer(commande, entree) {
    return this.#distant(commande, entree === undefined ? {} : { entree });
  }

  #exiger(commande, quoi, entree) {
    const { code, erreur } = this.#executer(commande, entree);
    if (code !== 0) throw new Error(`OVH : ${quoi} en échec (code ${code}) ${(erreur ?? '').trim()}`);
  }

  #tirer(c, manifeste, registre) {
    if (!registre?.jeton) return this.#exiger(c.tirage(manifeste), 'tirage des images');
    this.#exiger(c.connexionAuRegistre(registre.adresse, registre.utilisateur), 'connexion au registre', registre.jeton);
    try {
      this.#exiger(c.tirage(manifeste), 'tirage des images');
    } finally {
      this.#executer(c.deconnexion(registre.adresse));
    }
  }

  async #sain(c) {
    for (let essai = 1; essai <= this.essaisDeSante; essai += 1) {
      const etats = SERVICES_SURVEILLES.map((s) => this.#executer(c.etat(s)).sortie?.trim());
      if (etats.every((e) => e === 'healthy')) return true;
      if (essai < this.essaisDeSante) await this.#attendre(this.pauseMs);
    }
    return false;
  }

  #recharger(c) {
    const commande = c.rechargementDuRelais();
    if (!commande) return [];
    return this.#executer(commande).code === 0 ? [] : [`relais ${c.nginx} : configuration refusée ou rechargement en échec`];
  }

  async #mettreEnService(c) {
    const miseEnPlace = this.#executer(c.demarrage()).code === 0;
    const sante = miseEnPlace && await this.#sain(c);
    return { miseEnPlace, sante, relais: sante ? this.#recharger(c) : [] };
  }

  async #preparer(c, demande) {
    const dossier = `${demande.manifeste.version}-${exiger(HORODATAGE, demande.horodatage, 'horodatage')}`;
    this.#exiger(c.preparation(), 'préparation du palier');
    this.#exiger(c.depotDuPaquet(dossier), 'dépôt des fichiers de composition', demande.paquet);
    this.#tirer(c, demande.manifeste, demande.registre);
    this.#exiger(c.sauvegarde(`avant-${dossier}.dump`), 'sauvegarde de la base (pg_dump)');
    const precedent = this.#executer(c.versionPrecedente());
    const precedentExiste = precedent.code === 0 && Boolean(precedent.sortie?.trim());
    if (precedentExiste) this.#exiger(c.memoriserLaVersionCourante(), 'mémorisation de la version courante');
    return { dossier, precedentExiste };
  }

  async #retablir(c) {
    this.#journal('retour à la version précédente (images et composition; base et coffre inchangés)');
    if (this.#executer(c.retablissement()).code !== 0) return false;
    const { miseEnPlace, sante } = await this.#mettreEnService(c);
    return miseEnPlace && sante;
  }

  async deployer(demande, verifier) {
    const c = new CommandesOvh(demande.hote);
    const { dossier, precedentExiste } = await this.#preparer(c, demande);
    this.#exiger(c.activation(dossier), 'activation de la livraison', contenuDeLaLivraison(demande.manifeste));
    const { miseEnPlace, sante, relais } = await this.#mettreEnService(c);
    const verification = sante ? [...relais, ...await verifier()] : [];
    const decision = deciderLeRetourArriere({ miseEnPlace, sante, verification, precedentExiste, retourAutomatique: false });
    if (decision.action === ACTIONS.AUCUNE) {
      this.#executer(c.menage());
      this.#executer(c.menageDesImages(demande.manifeste));
      return { reussi: true, action: decision.action, motifs: [] };
    }
    if (decision.action !== ACTIONS.RETOUR_ARRIERE) return { reussi: false, action: decision.action, motifs: decision.motifs };
    const retabli = await this.#retablir(c);
    return { reussi: false, action: retabli ? ACTIONS.RETOUR_ARRIERE : 'retour-arriere-en-echec', motifs: decision.motifs };
  }
}

export function argumentsSsh({ hote, utilisateur, port = '22', cle, empreintesConnues }) {
  exiger(/^[A-Za-z0-9.-]+$/, hote, 'hôte SSH');
  exiger(/^[a-z_][a-z0-9_-]{0,31}$/, utilisateur, 'utilisateur SSH');
  exiger(/^\d{1,5}$/, String(port), 'port SSH');
  if (!cle || !empreintesConnues) throw new Error('OVH : clé SSH et fichier known_hosts épinglé requis');
  return ['ssh', '-o', 'BatchMode=yes', '-o', 'StrictHostKeyChecking=yes', '-o', `UserKnownHostsFile=${empreintesConnues}`,
    '-o', 'IdentitiesOnly=yes', '-i', cle, '-p', String(port), `${utilisateur}@${hote}`];
}
