import { useCallback, useEffect, useRef, useState } from 'react';
import { Pressable, StyleSheet, Text, TextInput, View } from 'react-native';

import { CarteDeTournee } from '../composants/CarteDeTournee';
import { GrosBouton } from '../composants/GrosBouton';
import { CaseACocher } from '../composants/Saisie';
import { ConfirmerAvecPreuve } from './ConfirmerAvecPreuve';
import { FormulairesDeVisite } from './FormulairesDeVisite';
import { RemiseEnPersonne } from './RemiseEnPersonne';
import { Ecran } from '../navigation';
import { TourneeDeLAppareil } from '../intervenant/appareil';
import { Choix, ListesDeSaisie, PaquetDeTournee, PlanDeTournee, VisiteDeTournee } from '../intervenant/contrats';
import {
  Construction,
  basculerLaTache,
  construireConfirmation,
  construireNote,
  listesUtilisables,
  motifExige,
  periodeExigee,
  refus,
} from '../intervenant/saisie';
import { formulairesDe, jourDeLEtablissement, preremplissagesDe } from '../intervenant/formulaires';
import { TraceDeSaisie } from '../intervenant/file-de-saisies';
import { etatDeLaCarte, jourLocal } from '../intervenant/carte-de-tournee';
import { bilan, etatDuReseau, expiration, libelleDeLaNature, libelleDeLEtat, libelles, lignesDeLElement, provenance, sansCarte } from '../intervenant/libelles';
import { dossierDe, dureeEnMinutes, heureLocale, obtenirLaTournee, parJour, ProvenanceDuPaquet } from '../intervenant/tournee';
import { momentDeLEtablissement } from '../intervenant/journee';
import { PERIODE_DE_RELEVE_MS, confirmeesDe, releverPendantLaTournee } from '../intervenant/trace-de-tournee';
import { heureDite } from '../intervenant/libelles-de-la-journee';
import {
  EtatDeLaVisite,
  cocher,
  debutDeLaConfirmation,
  interventionsDe,
  lireLaVisite,
  noterSurPlace,
  phraseDesInterventions,
} from '../intervenant/visite-en-cours';
import { theme } from '../theme';

/**
 * « Ma tournée » : l'horaire de l'intervenant, la fiche de chaque visite — consignes de sécurité en
 * tête —, et la saisie hors ligne de la confirmation et de la note (critères 6.4, 6.8 et 6.9 du Devis,
 * ADR-0050).
 *
 * <p>Toute saisie entre d'abord dans la file de l'appareil, puis part quand le réseau répond : à
 * l'ouverture, toutes les trente secondes tant que l'écran est ouvert, et sur demande. Chaque saisie dit
 * son état en toutes lettres; la couleur n'en porte jamais seule le sens.
 *
 * <p>La carte de la route du jour (critère 6.4, ADR-0104) précède la liste : le chemin planifié par les rues, les
 * visites numérotées dans l'ordre. Elle se retire hors ligne en le disant; la liste reste l'alternative complète.
 */

const PERIODE_DE_SYNCHRONISATION_MS = 30_000;

/** Silence de frappe avant que la note en cours soit gardée au coffre (critère 4.5, ADR-0057). */
const DELAI_DE_GARDE_DU_BROUILLON_MS = 800;

interface Proprietes {
  readonly tournee: TourneeDeLAppareil;
}

/** La carte de la route du jour, ou ce qui l'empêche, en toutes lettres. */
function CarteDuJour({ paquet, enLigne, archive }: {
  readonly paquet: PaquetDeTournee;
  readonly enLigne: boolean;
  readonly archive: string | null;
}) {
  const etat = etatDeLaCarte({ paquet, aujourdHui: jourLocal(new Date()), enLigne, archive });
  return (
    <View style={styles.jour}>
      <Text accessibilityRole="header" style={styles.sousTitre}>{libelles.carte}</Text>
      {etat.montree ? <CarteDeTournee donnees={etat.donnees} archive={etat.archive} />
        : <Text style={styles.texte} accessibilityLiveRegion="polite">{sansCarte(etat.raison)}</Text>}
    </View>
  );
}

/**
 * Hors ligne, un bandeau permanent dit ce qui attend sur l'appareil (critères 6.8 et 6.9, US-552). Il paraît et
 * disparaît avec le réseau, annoncé poliment : le perdre en cours de tournée ne doit pas passer inaperçu.
 */
function BandeauHorsLigne({ enLigne, traces }: { readonly enLigne: boolean; readonly traces: readonly TraceDeSaisie[] }) {
  const texte = etatDuReseau(enLigne, traces.filter((trace) => trace.etat === 'en-attente').length);
  return texte === null ? null : (
    <View style={styles.avertissement} accessibilityLiveRegion="polite" accessibilityRole="text">
      <Text style={styles.texteFort}>{texte}</Text>
    </View>
  );
}

export function MaTournee({ tournee }: Proprietes) {
  const [paquet, setPaquet] = useState<PaquetDeTournee | null>(null);
  const [origine, setOrigine] = useState<ProvenanceDuPaquet | null>(null);
  const [traces, setTraces] = useState<readonly TraceDeSaisie[]>([]);
  const [message, setMessage] = useState<string | null>(null);
  const [ouverte, setOuverte] = useState<string | null>(null);
  const [enSynchronisation, setEnSynchronisation] = useState(false);
  const [enLigne, setEnLigne] = useState(true);

  useEffect(() => tournee.suivreLeReseau(setEnLigne), [tournee]);

  const paquetCourant = useRef<PaquetDeTournee | null>(null);
  paquetCourant.current = paquet;

  // Critère 6.6 (ADR-0207) : si l'établissement l'a allumé, la position se relève pendant la tournée seulement.
  useEffect(() => {
    if (paquet?.traceExecutee?.recueillie !== true) {
      return undefined;
    }
    const minuterie = setInterval(() => void (async () => {
      const visites = (await tournee.coffre.lire<Readonly<Record<string, EtatDeLaVisite>>>('visitesEnCours')) ?? {};
      await releverPendantLaTournee(tournee.trace, { paquet, visites, confirmees: confirmeesDe(await tournee.file.etats()) },
        tournee.releverLaPosition, new Date());
    })(), PERIODE_DE_RELEVE_MS);
    return () => clearInterval(minuterie);
  }, [tournee, paquet]);

  const relireLesTraces = useCallback(async () => setTraces(await tournee.file.etats()), [tournee]);

  const synchroniser = useCallback(async () => {
    setEnSynchronisation(true);
    try {
      setMessage(bilan(await tournee.synchroniseur.synchroniser()));
      // Les positions de la tournée partent avec les saisies; sans réseau, elles attendent au coffre.
      await tournee.trace.envoyer(paquetCourant.current?.expireA ?? null);
      await relireLesTraces();
    } finally {
      setEnSynchronisation(false);
    }
  }, [tournee, relireLesTraces]);

  useEffect(() => {
    let vivant = true;
    void (async () => {
      const obtenue = await obtenirLaTournee(tournee.coffre, tournee.charger);
      if (vivant) {
        setPaquet(obtenue.paquet);
        setOrigine(obtenue.provenance);
        await synchroniser();
      }
    })();
    const minuterie = setInterval(() => void synchroniser(), PERIODE_DE_SYNCHRONISATION_MS);
    // Critère 6.9 : au retour du réseau, la file part sans attendre la minuterie.
    const arreterLEcoute = tournee.ecouterLeReseau(() => void synchroniser());
    return () => {
      vivant = false;
      clearInterval(minuterie);
      arreterLEcoute();
    };
  }, [tournee, synchroniser]);

  if (origine === null) {
    return (
      <Ecran titre={libelles.titre}>
        <Text style={styles.texte}>{libelles.chargement}</Text>
      </Ecran>
    );
  }

  const visiteOuverte = paquet?.visites.find((visite) => visite.occurrence === ouverte) ?? null;
  if (paquet && visiteOuverte) {
    // M04 (US-593) : la visite s'ouvre par-dessus la tournée, et son retour dit où il mène.
    const nom = dossierDe(paquet, visiteOuverte)?.nom ?? visiteOuverte.service ?? '';
    // Clé propre à la visite (US-610) : sans elle, React reprend le défilant de la tournée, et la fiche s'ouvre au
    // défilement de la liste — titre et retour hors de l'écran, lecteur d'écran au milieu de la fiche.
    return (
      <Ecran key={`visite-${visiteOuverte.occurrence}`} titre={libelles.visite(nom)}>
        <GrosBouton libelle={libelles.retour} nomAccessible={libelles.retourNom} variante="efface"
          onPress={() => setOuverte(null)} />
        <BandeauHorsLigne enLigne={enLigne} traces={traces} />
        {message ? <Text style={styles.texte} accessibilityRole="alert">{message}</Text> : null}
        <Visite
          paquet={paquet}
          visite={visiteOuverte}
          ouverte
          basculer={() => setOuverte(null)}
          tournee={tournee}
          apresSaisie={async () => {
            setMessage(libelles.enFile);
            await relireLesTraces();
            void synchroniser();
          }}
        />
        {/* Les saisies de cette visite, et leur sort : la visite se suit sans revenir à la liste. */}
        <ListeDesSaisies traces={traces.filter((trace) => trace.occurrence === visiteOuverte.occurrence)} />
      </Ecran>
    );
  }

  return (
    <Ecran titre={libelles.titre}>
      <Text style={styles.texte} accessibilityLiveRegion="polite">
        {provenance(origine, paquet?.telechargeA ?? null, paquet?.fuseau)}
      </Text>
      {paquet ? <Text style={styles.texte}>{expiration(paquet.expireA, paquet.fuseau)}</Text> : null}
      <BandeauHorsLigne enLigne={enLigne} traces={traces} />
      <View style={tournee.coffre.persistant ? styles.bandeau : styles.avertissement} accessibilityRole="text">
        <Text style={styles.texte}>{tournee.coffre.persistant ? libelles.chiffre : libelles.memoireSeule}</Text>
      </View>

      <GrosBouton libelle={libelles.synchroniser} enCours={enSynchronisation} onPress={() => void synchroniser()} />
      {message ? (
        <Text style={styles.texte} accessibilityRole="alert">{message}</Text>
      ) : null}

      {paquet ? <CarteDuJour paquet={paquet} enLigne={enLigne} archive={tournee.fondDeCarte} /> : null}

      {paquet && paquet.visites.length === 0 ? <Text style={styles.texte}>{libelles.aucuneVisite}</Text> : null}
      {paquet
        ? parJour(paquet).map(([jour, visites]) => (
          <View key={jour} style={styles.jour}>
            <Text accessibilityRole="header" style={styles.sousTitre}>{jour}</Text>
            {visites.map((visite) => (
              <Visite
                key={visite.occurrence}
                paquet={paquet}
                visite={visite}
                ouverte={ouverte === visite.occurrence}
                basculer={() => setOuverte(ouverte === visite.occurrence ? null : visite.occurrence)}
                tournee={tournee}
                apresSaisie={async () => {
                  setMessage(libelles.enFile);
                  await relireLesTraces();
                  void synchroniser();
                }}
              />
            ))}
          </View>
        ))
        : null}

      <ListeDesSaisies traces={traces} />
    </Ecran>
  );
}

/** Les saisies et leur état, jamais leur contenu (critère 6.9). */
function ListeDesSaisies({ traces }: { readonly traces: readonly TraceDeSaisie[] }) {
  return (
    <>
      <Text accessibilityRole="header" style={styles.sousTitre}>{libelles.saisies}</Text>
      {traces.length === 0 ? <Text style={styles.texte}>{libelles.aucuneSaisie}</Text> : null}
      {traces.map((trace) => (
        <View key={trace.identifiantClient} style={styles.carte} accessible accessibilityRole="text">
          <Text style={styles.texteFort}>
            {libelleDeLaNature(trace.nature)}
            {' — '}
            {libelleDeLEtat(trace.etat)}
          </Text>
          {trace.signee ? <Text style={styles.texte}>{libelles.noteSignee}</Text> : null}
          {trace.motif ? <Text style={styles.texte}>{trace.motif}</Text> : null}
        </View>
      ))}
    </>
  );
}

interface ProprietesDeVisite {
  readonly paquet: PaquetDeTournee;
  readonly visite: VisiteDeTournee;
  readonly ouverte: boolean;
  readonly basculer: () => void;
  readonly tournee: TourneeDeLAppareil;
  readonly apresSaisie: () => Promise<void>;
}

function Visite({ paquet, visite, ouverte, basculer, tournee, apresSaisie }: ProprietesDeVisite) {
  const dossier = dossierDe(paquet, visite);
  const entete = `${visite.debut}–${visite.fin} · ${dossier?.nom ?? visite.service ?? ''}`;
  const [enCours, setEnCours] = useState<EtatDeLaVisite | null>(null);

  useEffect(() => {
    let vivante = true;
    if (ouverte) {
      void lireLaVisite(tournee.coffre, visite.occurrence).then((etat) => vivante && setEnCours(etat));
    }
    return () => {
      vivante = false;
    };
  }, [ouverte, tournee, visite.occurrence]);

  if (ouverte) {
    return (
      <View style={styles.carte}>
        <View style={styles.entete}>
          <Text style={styles.texteFort}>{entete}</Text>
          <Text style={styles.texte}>{[visite.mode, visite.service].filter(Boolean).join(' · ')}</Text>
          {visite.annulee ? <Text style={styles.texteFort}>{libelles.annulee}</Text> : null}
        </View>
        {dossier && !visite.annulee ? (
          <Fiche paquet={paquet} visite={visite} dossier={dossier} tournee={tournee} apresSaisie={apresSaisie}
            enCours={enCours} changer={setEnCours} />
        ) : null}
      </View>
    );
  }
  return (
    <View style={styles.carte}>
      <Pressable
        accessibilityRole="button"
        accessibilityState={{ expanded: ouverte }}
        accessibilityLabel={`${entete}. ${visite.annulee ? libelles.annulee + '. ' : ''}${
          ouverte ? libelles.fermer : libelles.ouvrir}`}
        onPress={basculer}
        style={styles.entete}
      >
        <Text style={styles.texteFort}>{entete}</Text>
        <Text style={styles.texte}>{[visite.mode, visite.service].filter(Boolean).join(' · ')}</Text>
        {visite.annulee ? <Text style={styles.texteFort}>{libelles.annulee}</Text> : null}
      </Pressable>
    </View>
  );
}

interface ProprietesDeLaFiche {
  readonly paquet: PaquetDeTournee;
  readonly visite: VisiteDeTournee;
  readonly dossier: NonNullable<ReturnType<typeof dossierDe>>;
  readonly tournee: TourneeDeLAppareil;
  readonly apresSaisie: () => Promise<void>;
  readonly enCours: EtatDeLaVisite | null;
  readonly changer: (etat: EtatDeLaVisite) => void;
}

/** La fiche de la visite (M04) : consignes, sur place, à faire, adresse, plan, puis les saisies. */
function Fiche({ paquet, visite, dossier, tournee, apresSaisie, enCours, changer }: ProprietesDeLaFiche) {
  const interventions = interventionsDe(dossier);
  const surPlaceA = enCours?.surPlaceA ?? null;
  return (
    <View style={styles.fiche}>
      {/* Les consignes d'abord, et encadrées : c'est ce qu'on lit avant de frapper à la porte. */}
      <View style={styles.consignes} accessible accessibilityRole="alert">
        <Text style={styles.texteFort}>{libelles.consignes}</Text>
        {dossier.consignes.length === 0 ? <Text style={styles.texte}>{libelles.aucuneConsigne}</Text> : null}
        {dossier.consignes.map((consigne) => (
          <Text key={consigne} style={styles.texte}>⚠ {consigne}</Text>
        ))}
      </View>
      <SurPlace surPlaceA={surPlaceA} fuseau={paquet.fuseau}
        noter={async () => changer(await noterSurPlace(tournee.coffre, visite.occurrence, new Date(), paquet.expireA))} />
      <AFaire interventions={interventions} faites={enCours?.faites ?? []}
        cocher={async (cle, faite) => changer(await cocher(tournee.coffre, visite.occurrence, cle, faite, paquet.expireA))} />
      <Text style={styles.texteFort}>{libelles.adresse}</Text>
      <Text style={styles.texte}>{dossier.adresse ?? libelles.adresseInconnue}</Text>
      <Text style={styles.texteFort}>{libelles.plan}</Text>
      {dossier.plans.length === 0 ? <Text style={styles.texte}>{libelles.aucunPlan}</Text> : null}
      {dossier.plansALire ? dossier.plansALire.map((plan) => <PlanALire key={plan.type + plan.titre} plan={plan} />)
        : dossier.plans.map((plan) => <Text key={plan} style={styles.texte}>{plan}</Text>)}
      {/* US-644 (ADR-0265) : l'invitation au portail remise en personne, code QR et code montrés une seule fois. */}
      <RemiseEnPersonne usager={dossier.usager} suivreLeReseau={tournee.suivreLeReseau} fuseau={paquet.fuseau} />
      <Saisies
        visite={visite}
        usager={dossier.nom}
        listes={listesUtilisables(paquet)}
        signataire={paquet.intervenant}
        expireA={paquet.expireA}
        tournee={tournee}
        apresSaisie={apresSaisie}
        debutPropose={surPlaceA ? debutDeLaConfirmation(surPlaceA, paquet.fuseau) : null}
        interventionsFaites={phraseDesInterventions(interventions, enCours?.faites ?? [])}
      />
      <FormulairesDeVisite
        formulaires={formulairesDe(paquet, visite)}
        aujourdhui={jourDeLEtablissement(new Date(), paquet.fuseau)}
        preremplissages={(formulaire) => preremplissagesDe(paquet, visite, formulaire)}
        fuseau={paquet.fuseau}
        mettreEnFile={async (contenu) => {
          await tournee.file.remplir(visite, contenu);
          await apresSaisie();
        }}
      />
    </View>
  );
}

function SurPlace({ surPlaceA, fuseau, noter }: {
  readonly surPlaceA: string | null;
  readonly fuseau: string | undefined;
  readonly noter: () => Promise<void>;
}) {
  if (surPlaceA) {
    const { heure } = momentDeLEtablissement(new Date(surPlaceA), fuseau);
    return <Text style={styles.texteFort} accessibilityLiveRegion="polite">{libelles.surPlaceDepuis(heureDite(heure))}</Text>;
  }
  return <GrosBouton libelle={libelles.surPlace} onPress={() => void noter()} />;
}

function AFaire({ interventions, faites, cocher: changer }: {
  readonly interventions: readonly { readonly cle: string; readonly libelle: string }[];
  readonly faites: readonly string[];
  readonly cocher: (cle: string, faite: boolean) => Promise<void>;
}) {
  return (
    <View style={styles.fiche}>
      <Text style={styles.texteFort} accessibilityRole="header">{libelles.aFaire}</Text>
      {interventions.length === 0 ? <Text style={styles.texte}>{libelles.aucuneIntervention}</Text> : null}
      {interventions.map((intervention) => (
        <CaseACocher key={intervention.cle} libelle={intervention.libelle} coche={faites.includes(intervention.cle)}
          changer={(faite) => void changer(intervention.cle, faite)} />
      ))}
    </View>
  );
}

/** Un plan en vigueur, élément par élément (critère 4.2) : chaque ligne dit ce qu'elle porte. */
function PlanALire({ plan }: { readonly plan: PlanDeTournee }) {
  return (
    <View style={styles.carte}>
      <Text style={styles.texteFort}>{plan.titre}</Text>
      <Text style={styles.texte}>{`${plan.type} — ${libelles.planDepuis} ${plan.enVigueurDepuis} (v${plan.version})`}</Text>
      {plan.elements.map((element) => (
        <View key={element.probleme + element.objectif} accessible accessibilityRole="text">
          {lignesDeLElement(element).map((ligne) => <Text key={ligne} style={styles.texte}>{ligne}</Text>)}
        </View>
      ))}
    </View>
  );
}

interface ProprietesDeSaisies {
  readonly usager: string;
  readonly visite: VisiteDeTournee;
  readonly listes: ListesDeSaisie | null;
  /** Le compte qui signe les notes : celui que le paquet de tournée nomme (ADR-0171). */
  readonly signataire: string;
  readonly expireA: string | null;
  readonly tournee: TourneeDeLAppareil;
  readonly apresSaisie: () => Promise<void>;
  /** Début proposé à la confirmation : l'heure « sur place » (M04), à l'heure de l'établissement. */
  readonly debutPropose: string | null;
  /** Les interventions cochées, en une phrase à reprendre dans la note. */
  readonly interventionsFaites: string | null;
}

function Saisies(
  { visite, usager, listes, signataire, expireA, tournee, apresSaisie, debutPropose, interventionsFaites }: ProprietesDeSaisies,
) {
  const [statut, setStatut] = useState<string | null>(null);
  const [debut, setDebut] = useState(heureLocale(visite.jour, visite.debut));
  const [fin, setFin] = useState(heureLocale(visite.jour, visite.fin));
  const [motif, setMotif] = useState<string | null>(null);
  const [precision, setPrecision] = useState('');
  const [service, setService] = useState<string | null>(null);
  const [lieu, setLieu] = useState(visite.lieu ?? '');
  const [taches, setTaches] = useState<readonly string[]>([]);
  const [modeDeRealisation, setModeDeRealisation] = useState<string | null>(null);
  const [type, setType] = useState<string | null>(null);
  const [texte, setTexte] = useState('');
  const [duree, setDuree] = useState(String(dureeEnMinutes(visite.debut, visite.fin)));
  const [erreur, setErreur] = useState<string | null>(null);
  const [brouillonLu, setBrouillonLu] = useState(false);
  const garde = useRef<ReturnType<typeof setTimeout> | null>(null);

  // M04 : l'heure « sur place » devient le début proposé; elle reste corrigeable avant la mise en file.
  useEffect(() => {
    if (debutPropose) {
      setDebut(debutPropose);
    }
  }, [debutPropose]);

  // Critère 4.5 (ADR-0057) : la note en cours se reprend après une fermeture de l'application.
  useEffect(() => {
    let vivant = true;
    void tournee.brouillons.lire(visite.occurrence).then((brouillon) => {
      if (vivant && brouillon) {
        setType(brouillon.type);
        setTexte(brouillon.texte);
        setDuree(brouillon.duree);
      }
      if (vivant) {
        setBrouillonLu(true);
      }
    });
    return () => {
      vivant = false;
    };
  }, [tournee, visite.occurrence]);

  // Puis elle se garde au coffre — chiffrée, ou en mémoire seulement sans trousseau — après un silence de frappe.
  useEffect(() => {
    if (!brouillonLu) {
      return undefined;
    }
    garde.current = setTimeout(
      () => void tournee.brouillons.garder(visite.occurrence, { type, texte, duree }, expireA),
      DELAI_DE_GARDE_DU_BROUILLON_MS,
    );
    return () => {
      if (garde.current) {
        clearTimeout(garde.current);
      }
    };
  }, [brouillonLu, tournee, visite.occurrence, type, texte, duree, expireA]);

  if (!listes) {
    // Sans les listes de l'établissement, l'appareil ne fabrique aucun code : la saisie attend le réseau.
    return <Text style={styles.texteFort} accessibilityRole="alert">{refus.sansListes}</Text>;
  }

  const statutChoisi = listes.statuts.find((choix) => choix.id === statut);
  const motifChoisi = listes.motifs.find((choix) => choix.id === motif);
  const services = listes.services ?? [];
  const tachesProposees = listes.taches ?? [];
  // Critère 7.1 (US-620) : la saisie dit, comme à l'écran web, le service, le lieu et les tâches réalisées.
  const entree = { statut, debut, fin, motif, precision, service, lieu, taches, modeDeRealisation };
  // L'option vide désigne le service planifié : le serveur le reprend tel quel.
  const choixDeService: readonly Choix[] = [
    { id: '', libelle: libelles.servicePlanifie(visite.service), nature: null, precisionExigee: false }, ...services];
  // Addenda 3, Q19 (US-623) : l'option vide laisse le mode de réalisation non précisé.
  const modes = listes.modes ?? [];
  const choixDeMode: readonly Choix[] = [
    { id: '', libelle: libelles.modeNonPrecise, nature: null, precisionExigee: false }, ...modes];

  const mettreEnFile = async <T,>(construction: Construction<T>, action: (contenu: T) => Promise<unknown>) => {
    if ('erreur' in construction) {
      setErreur(construction.erreur);
      return;
    }
    setErreur(null);
    try {
      await action(construction.contenu);
      await apresSaisie();
    } catch (echec) {
      setErreur(echec instanceof Error ? echec.message : String(echec));
    }
  };

  return (
    <View style={styles.fiche}>
      <Text accessibilityRole="header" style={styles.texteFort}>{libelles.confirmation}</Text>
      <ChoixUnique titre={libelles.statut} choix={listes.statuts} valeur={statut} changer={setStatut} />
      {services.length > 0 ? (
        <ChoixUnique titre={libelles.serviceRendu} choix={choixDeService} valeur={service ?? ''}
          changer={(id) => setService(id === '' ? null : id)} />
      ) : null}
      {periodeExigee(statutChoisi) ? (
        <>
          <Champ libelle={libelles.debut} valeur={debut} changer={setDebut} />
          <Champ libelle={libelles.fin} valeur={fin} changer={setFin} />
          <Champ libelle={libelles.lieu} valeur={lieu} changer={setLieu} />
          {modes.length > 0 ? (
            <ChoixUnique titre={libelles.modeDeRealisation} choix={choixDeMode} valeur={modeDeRealisation ?? ''}
              changer={(id) => setModeDeRealisation(id === '' ? null : id)} />
          ) : null}
          {tachesProposees.length > 0 ? (
            <View style={styles.champBloc} role="group" accessibilityLabel={libelles.tachesRealisees}>
              <Text style={styles.texte}>{libelles.tachesRealisees}</Text>
              {tachesProposees.map((tache) => (
                <CaseACocher key={tache.id} libelle={tache.libelle} coche={taches.includes(tache.id)}
                  changer={() => setTaches((actuelles) => basculerLaTache(actuelles, tache.id))} />
              ))}
            </View>
          ) : null}
        </>
      ) : null}
      {motifExige(statutChoisi) ? (
        <>
          <ChoixUnique titre={libelles.motif} choix={listes.motifs} valeur={motif} changer={setMotif} />
          <Champ
            libelle={motifChoisi?.precisionExigee ? libelles.precisionExigee : libelles.precision}
            valeur={precision}
            changer={setPrecision}
            multiligne
          />
        </>
      ) : null}
      <GrosBouton
        libelle={libelles.confirmer}
        onPress={() => void mettreEnFile(
          construireConfirmation(listes, entree),
          (contenu) => tournee.file.confirmer(visite, contenu),
        )}
      />
      {/* Critère 7.6 (ADR-0103, ADR-0118) : signature de l'usager ou position, en ligne ou en file, si l'établissement les offre. */}
      <ConfirmerAvecPreuve
        occurrence={visite.occurrence}
        mecanismesEmportes={visite.mecanismes ?? []}
        usager={usager}
        mettreEnFile={async (contenu) => {
          await tournee.file.confirmer(visite, contenu);
          await apresSaisie();
        }}
        statut={statutChoisi?.libelle ?? '—'}
        listes={listes}
        constat={() => construireConfirmation(listes, entree)}
      />

      <Text accessibilityRole="header" style={styles.texteFort}>{libelles.note}</Text>
      <ChoixUnique titre={libelles.typeDeNote} choix={listes.typesDeNote} valeur={type} changer={setType} />
      <Champ libelle={libelles.texteDeNote} valeur={texte} changer={setTexte} multiligne />
      {interventionsFaites && !texte.includes(interventionsFaites) ? (
        <GrosBouton libelle={libelles.reprendreDansLaNote} variante="efface"
          onPress={() => setTexte((actuel) => (actuel ? `${actuel}\n${interventionsFaites}` : interventionsFaites))} />
      ) : null}
      <Champ libelle={libelles.duree} valeur={duree} changer={setDuree} numerique />
      {/* Addenda 1 Q24 (ADR-0171) : la note se signe sur l'appareil, et sa signature voyage avec elle dans la file. */}
      <Text style={styles.aide}>{libelles.signatureDeLaNote}</Text>
      <GrosBouton
        libelle={libelles.noter}
        onPress={() => void mettreEnFile(
          construireNote(listes, { type, resume: texte, dureeMinutes: Number(duree),
            realiseeA: new Date().toISOString() }),
          async (contenu) => {
            const signee = await tournee.signataire.signer(visite.occurrence, contenu, signataire);
            const trace = await tournee.file.noter(visite, signee);
            // La note est en file : son brouillon n'a plus à rester sur l'appareil.
            setType(null);
            setTexte('');
            await tournee.brouillons.oublier(visite.occurrence, expireA);
            return trace;
          },
        )}
      />
      <Text style={styles.aide} accessibilityLiveRegion="polite">
        {tournee.brouillons.persistants ? libelles.brouillonChiffre : libelles.brouillonMemoire}
      </Text>
      {erreur ? <Text style={styles.texteFort} accessibilityRole="alert">{erreur}</Text> : null}
    </View>
  );
}

interface ProprietesDeChoix {
  readonly titre: string;
  readonly choix: readonly Choix[];
  readonly valeur: string | null;
  readonly changer: (valeur: string) => void;
}

/**
 * Groupe de boutons radio : chaque option est une cible pleine largeur de 56 points, dont l'état choisi
 * est annoncé et écrit (puce pleine ou vide), jamais porté par la seule couleur.
 */
function ChoixUnique({ titre, choix, valeur, changer }: ProprietesDeChoix) {
  return (
    <View style={styles.champBloc} accessibilityRole="radiogroup" accessibilityLabel={titre}>
      <Text style={styles.texte}>{titre}</Text>
      {choix.map((option) => {
        const choisi = option.id === valeur;
        return (
          <Pressable
            key={option.id}
            accessibilityRole="radio"
            accessibilityState={{ checked: choisi }}
            aria-checked={choisi}
            accessibilityLabel={option.libelle}
            onPress={() => changer(option.id)}
            style={[styles.option, choisi && styles.optionChoisie]}
          >
            <Text style={styles.texte}>
              {choisi ? '◉' : '○'} {option.libelle}
              {choisi ? ` (${libelles.choisi})` : ''}
            </Text>
          </Pressable>
        );
      })}
    </View>
  );
}

interface ProprietesDeChamp {
  readonly libelle: string;
  readonly valeur: string;
  readonly changer: (valeur: string) => void;
  readonly multiligne?: boolean;
  readonly numerique?: boolean;
}

function Champ({ libelle, valeur, changer, multiligne = false, numerique = false }: ProprietesDeChamp) {
  return (
    <View style={styles.champBloc}>
      <Text style={styles.texte}>{libelle}</Text>
      <TextInput
        style={[styles.champ, multiligne && styles.champLong]}
        value={valeur}
        onChangeText={changer}
        multiline={multiligne}
        keyboardType={numerique ? 'number-pad' : 'default'}
        autoCapitalize="none"
        accessibilityLabel={libelle}
      />
    </View>
  );
}

const styles = StyleSheet.create({
  texte: { fontSize: theme.tailleTexte - 2, color: theme.texte },
  texteFort: { fontSize: theme.tailleTexte, color: theme.texte, fontWeight: '700' },
  aide: { fontSize: theme.tailleTexte - 4, color: theme.texteAttenue },
  sousTitre: { fontSize: theme.tailleTexte + 2, fontWeight: '700', color: theme.texte },
  jour: { gap: theme.espace3 },
  bandeau: { padding: theme.espace3, borderRadius: theme.rayon, backgroundColor: theme.succesFond },
  avertissement: {
    padding: theme.espace3,
    borderRadius: theme.rayon,
    borderWidth: 2,
    borderColor: theme.vigilance,
    backgroundColor: theme.vigilanceFond,
  },
  carte: {
    padding: theme.espace3,
    gap: theme.espace2,
    borderRadius: theme.rayon,
    borderWidth: 1,
    borderColor: theme.bordure,
    backgroundColor: theme.surface,
  },
  entete: { minHeight: theme.cibleMinimale, justifyContent: 'center', gap: theme.espace1 },
  fiche: { gap: theme.espace3 },
  consignes: {
    padding: theme.espace3,
    gap: theme.espace1,
    borderWidth: 3,
    borderColor: theme.vigilance,
    borderRadius: theme.rayon,
    backgroundColor: theme.vigilanceFond,
  },
  champBloc: { gap: theme.espace1 },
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
  champLong: { minHeight: theme.cibleMinimale * 2, textAlignVertical: 'top' },
});
