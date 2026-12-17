import { useMemo, useRef, useState } from 'react';
import { PanResponder, Pressable, StyleSheet, Text, TextInput, View, ViewStyle, useWindowDimensions } from 'react-native';

import { GrosBouton } from '../composants/GrosBouton';
import { ContenuDeConfirmation, ListesDeSaisie } from '../intervenant/contrats';
import { CONFIRMATIONS_EN_LIGNE, LOCALISATEUR_DE_L_APPAREIL, SIGNATURES_SUR_PLACE_EN_LIGNE } from '../intervenant/en-ligne';
import {
  LIBELLES_DES_MECANISMES,
  LIBELLES_DES_QUALITES,
  MecanismeMobile,
  MiseEnFile,
  Point,
  QualiteDuSignataire,
  Releve,
  SAISIE_VIDE,
  SEGMENTS_MINIMAUX,
  SaisieDeLaPreuve,
  cheminDuTrace,
  confirmerEnLigne,
  confirmerHorsLigne,
  estDejaConfirme,
  etatDeLaPosition,
  libellesDesPreuves,
  mecanismesMobiles,
  recapitulatif,
  segmentsDuChemin,
} from '../intervenant/preuves';
import { Construction } from '../intervenant/saisie';
import {
  OffreDeSignatureSurPlace,
  SignatureOuverte,
  libellesDeLaSignatureSurPlace,
  ouvrirLaSignatureSurPlace,
  signatureSurPlaceOfferte,
} from '../intervenant/signature-sur-place';
import { FenetreDeSignatureSurPlace } from '../composants/FenetreDeSignatureSurPlace';
import { theme } from '../theme';

/**
 * Confirmer une visite en ligne avec preuve (critère 7.6 du Devis, ADR-0103) : l'usager relit le récapitulatif et
 * signe sur l'appareil — tracé au doigt, ou nom tapé pour qui ne peut tracer —, ou l'intervenant confirme sur place,
 * sa position relevée une fois après l'avis. Écran tendu à l'usager : cibles de 56 points, chaque état écrit.
 *
 * <p>Les mécanismes proposés sont ceux que le serveur offre pour cette visite : la signature et la géolocalisation
 * n'apparaissent que si l'établissement les a activées. En ligne, et si l'établissement l'a retenue, la signature peut
 * aussi se faire sur place dans une session intégrée de VinaSign (ADR-0209, ADR-0262); le tracé reste le geste
 * principal, et le seul hors ligne (ADR-0118).
 */

interface Proprietes {
  readonly occurrence: string;
  /** Le constat saisi dans la fiche, construit par les règles de la saisie. */
  readonly constat: () => Construction<ContenuDeConfirmation>;
  readonly statut: string;
  /** Mécanismes emportés avec la tournée, employés quand le serveur ne répond pas (ADR-0118). */
  readonly mecanismesEmportes: readonly string[];
  /** Nom de l'usager emporté avec la tournée, pour le récapitulatif hors ligne. */
  readonly usager: string | null;
  readonly mettreEnFile: MiseEnFile;
  /** Les listes emportées : le récapitulatif y lit les libellés du service et des tâches (critère 7.1, US-620). */
  readonly listes?: ListesDeSaisie | null;
}

type Etat = { readonly phase: 'ferme' } | { readonly phase: 'chargement' }
  | { readonly phase: 'pret'; readonly mecanismes: readonly MecanismeMobile[]; readonly dejaConfirme: boolean;
      readonly usager: string | null; readonly horsLigne: boolean;
      readonly offreSurPlace: OffreDeSignatureSurPlace | null }
  | { readonly phase: 'indisponible' };

/**
 * Au doigt, la zone trace au lieu de faire défiler l'écran (US-626) : sans effet en natif, où le répondeur garde le
 * geste, mais nécessaire au rendu web, dont le navigateur prendrait sinon le glissé pour un défilement.
 */
const SANS_DEFILEMENT_TACTILE = { touchAction: 'none' } as unknown as ViewStyle;

/** Pas, en points, entre deux points dessinés d'un même trait : un trait continu sans bibliothèque de dessin. */
const PAS_DU_DESSIN = 3;

export function ConfirmerAvecPreuve({ occurrence, constat, statut, mecanismesEmportes, usager, mettreEnFile, listes }
  : Proprietes) {
  const [etat, setEtat] = useState<Etat>({ phase: 'ferme' });
  const [mode, setMode] = useState<MecanismeMobile | null>(null);
  const [saisie, setSaisie] = useState<SaisieDeLaPreuve>(SAISIE_VIDE);
  // Sur la saisie courante, non sur celle du rendu : la zone de tracé garde son répondeur, qui effacerait sinon le nom.
  const completer = (champs: Partial<SaisieDeLaPreuve>) => setSaisie((actuelle) => ({ ...actuelle, ...champs }));
  const [message, setMessage] = useState<string | null>(null);
  const [enCours, setEnCours] = useState(false);
  const [reseauPerdu, setReseauPerdu] = useState(false);
  const [ouverte, setOuverte] = useState<SignatureOuverte | null>(null);
  const emportes = mecanismesMobiles(mecanismesEmportes);

  const ouvrir = async () => {
    setEtat({ phase: 'chargement' });
    try {
      const lue = await CONFIRMATIONS_EN_LIGNE.occurrence(occurrence);
      const mecanismes = mecanismesMobiles(lue.mecanismes);
      setEtat({ phase: 'pret', mecanismes, dejaConfirme: estDejaConfirme(lue), usager: lue.usager,
        horsLigne: false, offreSurPlace: lue.signatureSurPlace ?? null });
      setReseauPerdu(false);
      setMessage(null);
      setMode(mecanismes[0] ?? null);
    } catch {
      setEtat({ phase: 'indisponible' });
    }
  };

  const poursuivreHorsLigne = () => {
    setEtat({ phase: 'pret', mecanismes: emportes, dejaConfirme: false, usager, horsLigne: true, offreSurPlace: null });
    // Sans réseau, pas de session de VinaSign : le tracé reprend, geste principal (ADR-0118).
    setSaisie((actuelle) => (actuelle.moyen === 'SUR_PLACE' ? { ...actuelle, moyen: 'TRACE', trace: '' } : actuelle));
    setMode(emportes[0] ?? null);
  };

  const confirmer = async (horsLigne: boolean) => {
    const construit = constat();
    if ('erreur' in construit) {
      setMessage(construit.erreur);
      return;
    }
    if (!mode) {
      return;
    }
    setEnCours(true);
    try {
      const entree = { constat: construit.contenu, saisie };
      if (!horsLigne && mode === 'SIGNATURE_DE_L_USAGER' && saisie.moyen === 'SUR_PLACE') {
        await ouvrirLaSession(entree);
        return;
      }
      const resultat = horsLigne ? await confirmerHorsLigne(mettreEnFile, mode, entree)
        : await confirmerEnLigne(CONFIRMATIONS_EN_LIGNE, occurrence, mode, entree);
      setMessage(resultat.message);
      setReseauPerdu('horsLigne' in resultat && resultat.horsLigne === true);
      if (resultat.confirme && etat.phase === 'pret') {
        setEtat({ ...etat, mecanismes: [], dejaConfirme: true });
      }
    } finally {
      setEnCours(false);
    }
  };

  /** La confirmation telle qu'elle sera signée part chez VinaSign; la session s'ouvre à la place du formulaire. */
  const ouvrirLaSession = async (entree: Parameters<typeof ouvrirLaSignatureSurPlace>[2]) => {
    const resultat = await ouvrirLaSignatureSurPlace(SIGNATURES_SUR_PLACE_EN_LIGNE, occurrence, entree);
    setMessage('erreur' in resultat ? resultat.erreur : null);
    setOuverte('erreur' in resultat ? null : resultat);
  };

  const apresLaSession = (resultat: { readonly confirme: boolean; readonly message: string }) => {
    setOuverte(null);
    setMessage(resultat.message);
    if (resultat.confirme && etat.phase === 'pret') {
      setEtat({ ...etat, mecanismes: [], dejaConfirme: true });
    }
  };

  if (ouverte) {
    return <FenetreDeSignatureSurPlace occurrence={occurrence} ouverte={ouverte}
      signataire={saisie.signataire.trim()} terminer={apresLaSession} />;
  }

  if (etat.phase === 'ferme') {
    return (
      <View style={styles.bloc}>
        <Text style={styles.aide}>{libellesDesPreuves.reseauExige}</Text>
        <GrosBouton libelle={libellesDesPreuves.ouvrir} variante="efface" onPress={() => void ouvrir()} />
      </View>
    );
  }
  if (etat.phase === 'chargement') {
    return <Text style={styles.texte} accessibilityLiveRegion="polite">{libellesDesPreuves.chargement}</Text>;
  }
  if (etat.phase === 'indisponible') {
    return (
      <View style={styles.bloc}>
        <Text style={styles.texteFort} accessibilityRole="alert">{libellesDesPreuves.indisponible}</Text>
        <GrosBouton libelle={libellesDesPreuves.reessayer} onPress={() => void ouvrir()} />
        {emportes.length > 0 ? (
          <GrosBouton libelle={libellesDesPreuves.mettreEnFile} variante="efface" onPress={poursuivreHorsLigne} />
        ) : null}
      </View>
    );
  }

  const construit = constat();
  return (
    <View style={styles.bloc}>
      <Text accessibilityRole="header" style={styles.texteFort}>{libellesDesPreuves.titre}</Text>
      {etat.dejaConfirme ? <Text style={styles.texteFort} accessibilityRole="alert">
        {message ?? libellesDesPreuves.dejaConfirme}</Text> : null}
      {!etat.dejaConfirme && etat.mecanismes.length === 0 ? (
        <Text style={styles.texte}>{libellesDesPreuves.aucunMecanisme}</Text>
      ) : null}
      {!etat.dejaConfirme && etat.mecanismes.length > 0 ? (
        <>
          <Options
            titre={libellesDesPreuves.mecanisme}
            options={etat.mecanismes.map((valeur) => ({ valeur, libelle: LIBELLES_DES_MECANISMES[valeur] }))}
            valeur={mode}
            changer={(choisi) => {
              setMode(choisi);
              // La zone se ferme avec son mécanisme : un tracé qui ne se voit plus ne part pas.
              completer({ trace: '' });
            }}
          />
          {mode === 'SIGNATURE_DE_L_USAGER' ? (
            <Signature
              recapitulatif={'erreur' in construit ? construit.erreur : recapitulatif(etat.usager, statut, construit.contenu, listes)}
              saisie={saisie}
              changer={completer}
              surPlace={signatureSurPlaceOfferte(etat.offreSurPlace, etat.horsLigne)}
              usager={etat.usager}
            />
          ) : null}
          {mode === 'GEOLOCALISATION' ? (
            <Position releve={saisie.releve} changer={(releve) => completer({ releve })} />
          ) : null}
          {etat.horsLigne ? (
            <GrosBouton libelle={libellesDesPreuves.reessayer} variante="efface" onPress={() => void ouvrir()} />
          ) : (
            <GrosBouton libelle={libellesDesPreuves.confirmer} enCours={enCours}
              onPress={() => void confirmer(false)} />
          )}
          {etat.horsLigne || reseauPerdu ? (
            <GrosBouton libelle={libellesDesPreuves.mettreEnFile} enCours={enCours}
              variante={etat.horsLigne ? undefined : 'efface'} onPress={() => void confirmer(true)} />
          ) : null}
          {message ? <Text style={styles.texteFort} accessibilityRole="alert">{message}</Text> : null}
        </>
      ) : null}
    </View>
  );
}

interface ProprietesDeSignature {
  readonly recapitulatif: string;
  readonly saisie: SaisieDeLaPreuve;
  readonly changer: (champs: Partial<SaisieDeLaPreuve>) => void;
  /** La session de VinaSign est offerte : une façon de signer de plus (ADR-0209). */
  readonly surPlace: boolean;
  readonly usager: string | null;
}

const FACONS_DE_SIGNER = [{ valeur: 'TRACE' as const, libelle: 'Tracer sa signature' },
  { valeur: 'NOM_TAPE' as const, libelle: 'Taper son nom (sans tracer)' }];
const SUR_PLACE = { valeur: 'SUR_PLACE' as const, libelle: libellesDeLaSignatureSurPlace.moyen };

function Signature({ recapitulatif: texte, saisie, changer, surPlace, usager }: ProprietesDeSignature) {
  // Hors ligne, ou l'offre retirée : la session n'est plus proposée, le tracé reprend (geste principal).
  const moyen = saisie.moyen === 'SUR_PLACE' && !surPlace ? 'TRACE' : saisie.moyen;
  return (
    <View style={styles.bloc}>
      <Text style={styles.texteFort}>{libellesDesPreuves.recapitulatif}</Text>
      <View style={styles.recapitulatif} accessible accessibilityRole="text">
        <Text style={styles.texte}>{texte}</Text>
      </View>
      <Options
        titre={libellesDesPreuves.qualite}
        options={(['USAGER', 'REPRESENTANT'] as const).map((valeur) => ({ valeur, libelle: LIBELLES_DES_QUALITES[valeur] }))}
        valeur={saisie.qualite}
        changer={(qualite: QualiteDuSignataire) => changer({ qualite })}
      />
      <Text style={styles.texte}>{libellesDesPreuves.signataire}</Text>
      <TextInput
        style={styles.champ}
        value={saisie.signataire}
        onChangeText={(signataire) => changer({ signataire })}
        maxLength={200}
        accessibilityLabel={libellesDesPreuves.signataire}
      />
      <Options
        titre={libellesDesPreuves.moyen}
        options={surPlace ? [...FACONS_DE_SIGNER, SUR_PLACE] : FACONS_DE_SIGNER}
        valeur={moyen}
        changer={(choisi) => changer({ moyen: choisi, trace: '' })}
      />
      {moyen === 'TRACE' ? <Trace changer={(trace) => changer({ trace })} /> : null}
      {moyen === 'NOM_TAPE' ? <Text style={styles.texte}>{libellesDesPreuves.nomTape}</Text> : null}
      {moyen === 'SUR_PLACE' ? <Text style={styles.texte}>{libellesDeLaSignatureSurPlace.avis}</Text> : null}
      {moyen === 'SUR_PLACE' && saisie.qualite === 'REPRESENTANT' ? (
        <Text style={styles.texte}>{libellesDeLaSignatureSurPlace.auNomDe(usager ?? '—')}</Text>
      ) : null}
    </View>
  );
}

/** Zone de tracé : les points du doigt, captés par PanResponder et rendus en petits points, sans module natif. */
function Trace({ changer }: { readonly changer: (trace: string) => void }) {
  const traits = useRef<Point[][]>([]);
  const cadre = useRef({ largeur: 1, hauteur: 1 });
  const [points, setPoints] = useState<readonly Point[]>([]);
  const [segments, setSegments] = useState(0);
  const fenetre = useWindowDimensions();

  const publier = () => {
    const chemin = cheminDuTrace(traits.current, cadre.current.largeur, cadre.current.hauteur);
    setSegments(segmentsDuChemin(chemin));
    changer(chemin);
  };

  const ajouter = (x: number, y: number) => {
    const trait = traits.current[traits.current.length - 1];
    const precedent = trait?.[trait.length - 1];
    trait?.push({ x, y });
    const nouveaux: Point[] = [];
    if (precedent) {
      const pas = Math.max(1, Math.ceil(Math.hypot(x - precedent.x, y - precedent.y) / PAS_DU_DESSIN));
      for (let rang = 1; rang <= pas; rang++) {
        nouveaux.push({ x: precedent.x + ((x - precedent.x) * rang) / pas, y: precedent.y + ((y - precedent.y) * rang) / pas });
      }
    } else {
      nouveaux.push({ x, y });
    }
    setPoints((actuels) => [...actuels, ...nouveaux]);
  };

  const repondeur = useMemo(() => PanResponder.create({
    onStartShouldSetPanResponder: () => true,
    onMoveShouldSetPanResponder: () => true,
    onPanResponderGrant: (evenement) => {
      traits.current.push([]);
      ajouter(evenement.nativeEvent.locationX, evenement.nativeEvent.locationY);
    },
    onPanResponderMove: (evenement) => ajouter(evenement.nativeEvent.locationX, evenement.nativeEvent.locationY),
    onPanResponderRelease: publier,
    onPanResponderTerminate: publier,
  // Les références suffisent : le répondeur se crée une fois pour la zone.
  }), []);

  const effacer = () => {
    traits.current = [];
    setPoints([]);
    publier();
  };

  return (
    <View style={styles.bloc}>
      <View
        style={[styles.zone, SANS_DEFILEMENT_TACTILE]}
        accessible
        accessibilityRole="image"
        accessibilityLabel={libellesDesPreuves.zone}
        onLayout={(evenement) => {
          cadre.current = { largeur: evenement.nativeEvent.layout.width, hauteur: evenement.nativeEvent.layout.height };
        }}
        {...repondeur.panHandlers}
      >
        {points.map((point, rang) => (
          <View key={rang} pointerEvents="none" style={[styles.point, { left: point.x - 2, top: point.y - 2 }]} />
        ))}
      </View>
      {fenetre.height > fenetre.width ? <Text style={styles.aide}>{libellesDesPreuves.paysage}</Text> : null}
      <Text style={styles.texte} accessibilityLiveRegion="polite">
        {segments >= SEGMENTS_MINIMAUX ? libellesDesPreuves.traceFait : libellesDesPreuves.traceVide}
      </Text>
      <GrosBouton libelle={libellesDesPreuves.effacer} variante="efface" onPress={effacer} />
    </View>
  );
}

function Position({ releve, changer }: { readonly releve: Releve | null; readonly changer: (releve: Releve) => void }) {
  const [enCours, setEnCours] = useState(false);
  const relever = async () => {
    setEnCours(true);
    try {
      changer(await LOCALISATEUR_DE_L_APPAREIL.relever());
    } finally {
      setEnCours(false);
    }
  };
  return (
    <View style={styles.bloc}>
      <Text style={styles.texte}>{libellesDesPreuves.avisPosition}</Text>
      <GrosBouton libelle={libellesDesPreuves.relever} enCours={enCours} onPress={() => void relever()} />
      <GrosBouton libelle={libellesDesPreuves.refuser} variante="efface"
        onPress={() => changer({ indisponible: 'PERMISSION_REFUSEE' })} />
      <Text style={styles.texte} accessibilityLiveRegion="polite">{etatDeLaPosition(releve)}</Text>
    </View>
  );
}

interface ProprietesDOptions<T extends string> {
  readonly titre: string;
  readonly options: readonly { readonly valeur: T; readonly libelle: string }[];
  readonly valeur: T | null;
  readonly changer: (valeur: T) => void;
}

/** Boutons radio pleine largeur, état écrit et annoncé, jamais porté par la seule couleur. */
function Options<T extends string>({ titre, options, valeur, changer }: ProprietesDOptions<T>) {
  return (
    <View style={styles.bloc} accessibilityRole="radiogroup" accessibilityLabel={titre}>
      <Text style={styles.texte}>{titre}</Text>
      {options.map((option) => {
        const choisi = option.valeur === valeur;
        return (
          <Pressable
            key={option.valeur}
            accessibilityRole="radio"
            accessibilityState={{ checked: choisi }}
            aria-checked={choisi}
            accessibilityLabel={option.libelle}
            // Retoucher l'option choisie ne change rien : la saisie qui en dépend reste.
            onPress={() => (choisi ? undefined : changer(option.valeur))}
            style={[styles.option, choisi && styles.optionChoisie]}
          >
            <Text style={styles.texte}>{choisi ? '◉' : '○'} {option.libelle}{choisi ? ' (choisi)' : ''}</Text>
          </Pressable>
        );
      })}
    </View>
  );
}

const styles = StyleSheet.create({
  bloc: { gap: theme.espace2 },
  texte: { fontSize: theme.tailleTexte - 2, color: theme.texte },
  texteFort: { fontSize: theme.tailleTexte, color: theme.texte, fontWeight: '700' },
  aide: { fontSize: theme.tailleTexte - 4, color: theme.texteAttenue },
  recapitulatif: {
    padding: theme.espace3,
    borderWidth: 1,
    borderColor: theme.bordureControle,
    borderRadius: theme.rayon,
    backgroundColor: theme.surfaceAttenuee,
  },
  champ: {
    minHeight: theme.cibleMinimale,
    borderWidth: 2,
    borderColor: theme.bordureControle,
    borderRadius: theme.rayon,
    paddingHorizontal: theme.espace3,
    fontSize: theme.tailleTexte,
    color: theme.texte,
    backgroundColor: theme.surface,
  },
  zone: {
    width: '100%',
    aspectRatio: 2,
    borderWidth: 2,
    borderColor: theme.texteAttenue,
    borderRadius: theme.rayon,
    backgroundColor: theme.surface,
    overflow: 'hidden',
  },
  point: { position: 'absolute', width: 4, height: 4, borderRadius: 2, backgroundColor: theme.texte },
  option: {
    minHeight: theme.cibleMinimale,
    justifyContent: 'center',
    paddingHorizontal: theme.espace3,
    borderWidth: 2,
    borderColor: theme.bordureControle,
    borderRadius: theme.rayon,
    backgroundColor: theme.surface,
  },
  optionChoisie: { borderWidth: 3, borderColor: theme.accent, backgroundColor: theme.surfaceAttenuee },
});
