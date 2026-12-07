import { useCallback, useEffect, useState } from 'react';
import { Pressable, StyleSheet, Text, View } from 'react-native';

import { GrosBouton } from '../composants/GrosBouton';
import { CaseACocher, Champ, ChoixUnique } from '../composants/Saisie';
import {
  correctionDeLaSignature,
  etapeAttendue,
  libelleDuGeste,
  libellesDesSignatures as libelles,
  phraseDeLEchec,
} from '../intervenant/libelles-des-signatures';
import {
  ChampDeLaSignature,
  DocumentATraiter,
  DocumentDeSignature,
  Geste,
  PortDesSignatures,
  accomplirLeGeste,
  cleDe,
  gestesOfferts,
  preparerLeGeste,
} from '../intervenant/signatures';
import { Ecran } from '../navigation';
import { theme } from '../theme';

interface Proprietes {
  readonly port: PortDesSignatures;
  /** Revient à « Ma journée », d'où l'écran est atteint (M01, compteur « À signer »). */
  readonly retour: () => void;
}

type File = readonly DocumentATraiter[] | 'chargement' | 'echec';

const cleDeLigne = (document: DocumentATraiter) => `${document.type}:${document.document}`;

/**
 * Documents à signer (M07, US-591; Devis 4.8, 4.2) : la file des documents dont l'étape ouverte attend la personne,
 * chacun lu puis cosigné, approuvé ou refusé avec motif. Chaque acte redemande le mot de passe (ADR-0041).
 */
export function DocumentsASigner({ port, retour }: Proprietes) {
  const [file, setFile] = useState<File>('chargement');
  const [ouvert, setOuvert] = useState<string | null>(null);
  const [annonce, setAnnonce] = useState<string | null>(null);

  const charger = useCallback(async () => {
    setFile('chargement');
    try {
      setFile(await port.aTraiter());
    } catch {
      setFile('echec');
    }
  }, [port]);

  useEffect(() => {
    void charger();
  }, [charger]);

  const fait = (phrase: string) => {
    setAnnonce(phrase);
    setOuvert(null);
    void charger();
  };

  return (
    <Ecran titre={libelles.titre}>
      <GrosBouton libelle={libelles.retour} variante="efface" onPress={retour} />
      {annonce ? <Text style={styles.succes} accessibilityRole="alert">{annonce}</Text> : null}
      {file === 'chargement' ? <Text style={styles.texte}>{libelles.chargement}</Text> : null}
      {file === 'echec' ? (
        <View style={styles.carte}>
          <Text style={styles.alerte} accessibilityRole="alert">{libelles.echec}</Text>
          <GrosBouton libelle={libelles.reessayer} onPress={() => void charger()} />
        </View>
      ) : null}
      {Array.isArray(file) && file.length === 0 ? <Text style={styles.texte}>{libelles.aucun}</Text> : null}
      {Array.isArray(file) ? file.map((document) => (
        <CarteDuDocument
          key={cleDeLigne(document)}
          document={document}
          ouvert={ouvert === cleDeLigne(document)}
          basculer={() => {
            setAnnonce(null);
            setOuvert(ouvert === cleDeLigne(document) ? null : cleDeLigne(document));
          }}
          port={port}
          fait={fait}
        />
      )) : null}
    </Ecran>
  );
}

interface ProprietesDeLaCarte {
  readonly document: DocumentATraiter;
  readonly ouvert: boolean;
  readonly basculer: () => void;
  readonly port: PortDesSignatures;
  readonly fait: (phrase: string) => void;
}

function CarteDuDocument({ document, ouvert, basculer, port, fait }: ProprietesDeLaCarte) {
  return (
    <View style={styles.carte}>
      <Text style={styles.etape}>{etapeAttendue(document)}</Text>
      <Text style={styles.titreDeCarte} accessibilityRole="header">{document.titre}</Text>
      <Text style={styles.texte}>{libelles.pour(document.libelleDuType, document.nomDeLUsager)}</Text>
      <Text style={styles.discret}>{libelles.signePar(document.auteur, document.signeLeLocal)}</Text>
      <Text style={styles.discret}>{libelles.attendu(document.role.libelle)}</Text>
      <Pressable
        accessibilityRole="button"
        accessibilityState={{ expanded: ouvert }}
        aria-expanded={ouvert}
        accessibilityLabel={ouvert ? libelles.fermer : libelles.lire(document.titre)}
        onPress={basculer}
        style={styles.bouton}
      >
        <Text style={styles.texteDuBouton}>{ouvert ? libelles.fermer : libelles.lire(document.titre)}</Text>
      </Pressable>
      {ouvert ? <LectureEtDecision aTraiter={document} port={port} fait={fait} /> : null}
    </View>
  );
}

interface ProprietesDeLaLecture {
  readonly aTraiter: DocumentATraiter;
  readonly port: PortDesSignatures;
  readonly fait: (phrase: string) => void;
}

function LectureEtDecision({ aTraiter, port, fait }: ProprietesDeLaLecture) {
  const [document, setDocument] = useState<DocumentDeSignature | 'chargement' | 'echec'>('chargement');

  useEffect(() => {
    port.document(cleDe(aTraiter)).then(setDocument, () => setDocument('echec'));
  }, [port, aTraiter]);

  if (document === 'chargement') {
    return <Text style={styles.texte}>{libelles.chargement}</Text>;
  }
  if (document === 'echec') {
    return <Text style={styles.alerte} accessibilityRole="alert">{libelles.documentIllisible}</Text>;
  }
  const gestes = gestesOfferts(document);
  return (
    <View style={styles.lecture}>
      {document.empreinte ? <Text style={styles.discret}>{libelles.empreinte(document.empreinte)}</Text> : null}
      {document.integre === true ? <Text style={styles.texte}>{libelles.integre}</Text> : null}
      {document.integre === false ? <Text style={styles.alerte} accessibilityRole="alert">{libelles.altere}</Text> : null}
      {document.actes.length > 0 ? (
        <View style={styles.actes}>
          <Text style={styles.etiquette}>{libelles.actes}</Text>
          {document.actes.map((acte) => (
            <Text key={`${acte.etape}-${acte.nom}-${acte.leLocal}`} style={styles.discret}>
              {[acte.etape, acte.issue, acte.nom, acte.leLocal, acte.motif].filter(Boolean).join(' · ')}
            </Text>
          ))}
        </View>
      ) : null}
      {document.signaturePersonnelle?.exigee ? <Text style={styles.texte}>{libelles.lireAuPoste}</Text> : null}
      {gestes.length === 0 && !document.signaturePersonnelle?.exigee
        ? <Text style={styles.texte}>{libelles.aucunGeste}</Text> : null}
      {gestes.length > 0 ? <Decision aTraiter={aTraiter} gestes={gestes} port={port} fait={fait} /> : null}
    </View>
  );
}

interface ProprietesDeLaDecision {
  readonly aTraiter: DocumentATraiter;
  readonly gestes: readonly Geste[];
  readonly port: PortDesSignatures;
  readonly fait: (phrase: string) => void;
}

function Decision({ aTraiter, gestes, port, fait }: ProprietesDeLaDecision) {
  const options = gestes.map((geste) => ({ id: libelleDuGeste(geste), libelle: libelleDuGeste(geste), geste }));
  const [choix, setChoix] = useState(options[0]?.id ?? '');
  const [lu, setLu] = useState(false);
  const [motif, setMotif] = useState('');
  const [motDePasse, setMotDePasse] = useState('');
  const [code, setCode] = useState('');
  const [champ, setChamp] = useState<ChampDeLaSignature | null>(null);
  const [echec, setEchec] = useState<string | null>(null);
  const [enCours, setEnCours] = useState(false);
  const choisie = options.find((option) => option.id === choix) ?? options[0];
  if (!choisie) {
    return null;
  }
  const erreur = (nom: ChampDeLaSignature) => (champ === nom ? correctionDeLaSignature(nom) : null);

  const confirmer = async () => {
    setEchec(null);
    const verdict = preparerLeGeste(choisie.geste, { motDePasse, code, motif, lu });
    if (!verdict.valide) {
      setChamp(verdict.champ);
      return;
    }
    setChamp(null);
    setEnCours(true);
    const issue = await accomplirLeGeste(port, cleDe(aTraiter), verdict.corps);
    setEnCours(false);
    // La preuve est consommée par l'acte, qu'il aboutisse ou non : le mot de passe ne resservira pas.
    setMotDePasse('');
    setCode('');
    if (issue.reussi) {
      fait(libelles.reussi(choisie.libelle));
      return;
    }
    setEchec(phraseDeLEchec(issue.echec));
  };

  return (
    <View style={styles.lecture}>
      <CaseACocher libelle={libelles.lu} coche={lu} changer={setLu} erreur={erreur('lecture')} />
      <ChoixUnique titre={libelles.geste} options={options} valeur={choisie.id} changer={setChoix}
        motChoisi={libelles.choisi} />
      {choisie.geste.nature === 'refus' ? (
        <Champ libelle={libelles.motif} valeur={motif} changer={setMotif} multiligne erreur={erreur('motif')} />
      ) : null}
      <Champ libelle={libelles.motDePasse} valeur={motDePasse} changer={setMotDePasse} secret
        erreur={erreur('motDePasse')} />
      <Champ libelle={libelles.code} valeur={code} changer={setCode} numerique />
      {echec ? <Text style={styles.alerte} accessibilityRole="alert">{echec}</Text> : null}
      <GrosBouton libelle={enCours ? libelles.enCours : `${libelles.confirmer} : ${choisie.libelle}`}
        enCours={enCours} onPress={() => void confirmer()} />
    </View>
  );
}

const styles = StyleSheet.create({
  carte: {
    backgroundColor: theme.surface,
    borderRadius: theme.rayon,
    borderWidth: 1,
    borderColor: theme.bordure,
    padding: theme.espace4,
    gap: theme.espace2,
  },
  etape: { fontSize: theme.tailleTexte - 2, fontWeight: '700', color: theme.accent },
  titreDeCarte: { fontSize: theme.tailleTexte, fontWeight: '700', color: theme.texte },
  etiquette: { fontSize: theme.tailleTexte - 2, fontWeight: '700', color: theme.texte },
  texte: { fontSize: theme.tailleTexte - 2, color: theme.texte },
  discret: { fontSize: theme.tailleTexte - 2, color: theme.texteAttenue },
  alerte: { fontSize: theme.tailleTexte - 2, color: theme.critique, fontWeight: '700' },
  succes: {
    fontSize: theme.tailleTexte - 2,
    color: theme.texte,
    fontWeight: '700',
    padding: theme.espace3,
    borderRadius: theme.rayon,
    borderWidth: 2,
    borderColor: theme.accent,
  },
  bouton: {
    minHeight: theme.cibleMinimale,
    justifyContent: 'center',
    paddingHorizontal: theme.espace3,
    borderRadius: theme.rayon,
    borderWidth: 1,
    borderColor: theme.bordureControle,
  },
  texteDuBouton: { fontSize: theme.tailleTexte - 2, color: theme.accent, fontWeight: '700' },
  lecture: { gap: theme.espace3 },
  actes: { gap: theme.espace1 },
});
