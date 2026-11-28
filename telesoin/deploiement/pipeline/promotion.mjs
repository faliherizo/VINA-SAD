// Porte de promotion (ADR-0162) : une empreinte ne monte d'un palier que si elle a franchi le palier inférieur.
//
// La preuve est une attestation in-toto signée (cosign), attachée à l'image dans le registre par le gabarit de
// déploiement après la vérification réussie d'un palier. Elle vaut pour les deux orchestrateurs et survit à
// l'exécution qui l'a produite : relancer une promotion plus tard, ou depuis l'autre orchestrateur, exige la même preuve.
// Faute de preuve lisible — attestation absente, signature d'une autre identité, registre injoignable —, refus.

export const TYPE_DE_PREDICAT = 'https://telesoin.vinaitsolution.com/attestations/palier-franchi/v1';

export function predicatDePalier({ palier, version, cible, execution, horodatage }) {
  return { palier: palier.nom, version, cible, resultat: 'reussi', execution, horodatage };
}

function enonceDeLEnveloppe(ligne) {
  try {
    const enveloppe = JSON.parse(ligne);
    return JSON.parse(Buffer.from(enveloppe.payload ?? '', 'base64').toString('utf8'));
  } catch {
    return null;
  }
}

// Sortie de « cosign verify-attestation » : une enveloppe DSSE (JSON) par ligne, charge utile in-toto en base64.
export function lireLesAttestations(sortie) {
  return (sortie ?? '').split('\n').filter((l) => l.trim()).map(enonceDeLEnveloppe)
    .filter((enonce) => enonce?.predicateType === TYPE_DE_PREDICAT)
    .map((enonce) => ({
      empreintes: (enonce.subject ?? []).map((s) => `sha256:${s.digest?.sha256 ?? ''}`),
      predicat: enonce.predicate ?? {},
    }));
}

function prouveLePalier(attestation, image, palier, version) {
  const p = attestation.predicat;
  return attestation.empreintes.includes(image.empreinte)
    && p.palier === palier.nom && p.resultat === 'reussi' && p.version === version;
}

function motifsDeReference(palier, reference, etiquetteVerifiee) {
  const motifs = [];
  if (!palier.admetLaReference(reference)) {
    motifs.push(`la référence « ${reference ?? ''} » ne peut pas être déployée au palier ${palier.nom}`);
  }
  if (palier.exigeEtiquetteSignee && !etiquetteVerifiee) {
    motifs.push(`le palier ${palier.nom} exige une étiquette de version signée par un signataire autorisé`);
  }
  return motifs;
}

function motifsDePreuve(palier, manifeste, attestationsParImage) {
  const precedent = palier.precedent;
  if (!precedent) return [];
  return manifeste.images
    .filter((image) => !(attestationsParImage.get(image.nom) ?? []).some((a) => prouveLePalier(a, image, precedent, manifeste.version)))
    .map((image) => `${image.nom} (${image.empreinte}) n'a pas franchi le palier ${precedent.nom} en version ${manifeste.version}`);
}

export function deciderLaPromotion({ palier, reference, manifeste, attestationsParImage = new Map(), etiquetteVerifiee = false }) {
  const motifs = [
    ...motifsDeReference(palier, reference, etiquetteVerifiee),
    ...motifsDePreuve(palier, manifeste, attestationsParImage),
  ];
  return Object.freeze({ admise: motifs.length === 0, motifs: Object.freeze(motifs) });
}

// Identité attendue du signataire des attestations. Sur GitHub : signature sans clé (Fulcio), certificat émis à
// l'identité du gabarit de déploiement de CE dépôt. Sur Azure DevOps : clé du Key Vault (azurekms://…).
export function optionsDeVerificationCosign({ identite, emetteur, cle }) {
  if (cle) return ['--key', cle];
  if (identite && emetteur) return ['--certificate-identity-regexp', identite, '--certificate-oidc-issuer', emetteur];
  throw new Error('vérification cosign : TELESOIN_COSIGN_CLE, ou TELESOIN_COSIGN_IDENTITE et TELESOIN_COSIGN_EMETTEUR, sont requis');
}

export function commandeDeLectureDesAttestations(image, verification) {
  return ['cosign', 'verify-attestation', '--type', TYPE_DE_PREDICAT, ...optionsDeVerificationCosign(verification), image.reference];
}

// Signataires autorisés des étiquettes de version (format « allowed signers » d'OpenSSH) : une ligne par clé publique.
export function nombreDeSignataires(texte) {
  return (texte ?? '').split('\n').map((l) => l.trim()).filter((l) => l && !l.startsWith('#')).length;
}

export function commandeDeVerificationDeLEtiquette(etiquette, fichierSignataires) {
  return ['git', '-c', 'gpg.format=ssh', '-c', `gpg.ssh.allowedSignersFile=${fichierSignataires}`, 'verify-tag', etiquette];
}
