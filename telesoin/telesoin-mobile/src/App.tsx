import { StatusBar } from 'expo-status-bar';
/*
 * La zone sûre vient de « react-native-safe-area-context », non du cœur.
 *
 * « SafeAreaView » de React Native est déprécié et disparaîtra : il ne connaît que l'encoche
 * d'iOS, ignore les découpes d'Android et ne sait rien de la barre de gestes. Sur un téléphone
 * récent, cela met la barre d'onglets sous la barre système — c'est-à-dire hors d'atteinte du
 * pouce, exactement là où l'application en a le plus besoin.
 */
import { SafeAreaProvider, SafeAreaView } from 'react-native-safe-area-context';
import { useCallback, useEffect, useRef, useState } from 'react';
import {
  ActivityIndicator,
  Linking,
  Platform,
  Pressable,
  StyleSheet,
  Text,
  View,
} from 'react-native';

import { Activation } from './ecrans/Activation';
import { ChangerMotDePasse } from './ecrans/ChangerMotDePasse';
import { ChoisirLaPersonne } from './ecrans/ChoisirLaPersonne';
import { Connexion } from './ecrans/Connexion';
import { Accueil } from './ecrans/Accueil';
import { MesDocuments } from './ecrans/MesDocuments';
import { MaSanteEcran } from './ecrans/MaSante';
import { MesTaches } from './ecrans/MesTaches';
import { MaTournee } from './ecrans/MaTournee';
import { TachesDeLIntervenante } from './ecrans/TachesDeLIntervenante';
import { DocumentsASigner } from './ecrans/DocumentsASigner';
import { EnvoisEtHorsLigne } from './ecrans/EnvoisEtHorsLigne';
import { MessagesDeLEquipe } from './ecrans/MessagesDeLEquipe';
import { JourneeDeLIntervenante } from './ecrans/JourneeDeLIntervenante';
import { creerLaTourneeDeLAppareil } from './intervenant/appareil';
import { libelles as libellesDeLaTournee } from './intervenant/libelles';
import { libellesDesEchanges } from './intervenant/libelles-des-echanges';
import { libellesDesTaches } from './intervenant/libelles-des-taches';
import { libellesDeLaJournee } from './intervenant/libelles-de-la-journee';
import { personnesDeLaTournee } from './intervenant/taches';
import { envoyerLesChangementsEnAttente } from './intervenant/taches-hors-ligne';
import { obtenirLaTournee } from './intervenant/tournee';
import { passerelleDeLAppareil } from './intervenant/notifications-de-l-appareil';
import { activerLesNotificationsPoussees } from './intervenant/notifications-poussees';
import { Messagerie } from './ecrans/Messagerie';
import { MonCompte } from './ecrans/MonCompte';
import { MesConsentements } from './ecrans/MesConsentements';
import { BarreDOnglets, Onglet, moduleAMontrer, ongletsOfferts, useDisposition } from './navigation';
import {
  AccesAUnAppel,
  AppelOuvert,
  appelsOuverts,
  entrerDansLAppel,
  inscrireLAppareilDeSonnerie,
  retirerLAppareilDeSonnerie,
  refuserLAppel,
  chargerLesFiches,
  chargerLesMessages,
  chargerLesModulesOfferts,
  chargerLesOngletsOuverts,
  enregistrerMonAppareil,
  mesAcces,
  viderLaFile,
} from './services/api';
import { UsagerAccessible } from './services/contrats';
import { estAccompagnant } from './local/accompagnement';
import { jetonDuLien } from './local/activation';
import { messagerieAMontrer } from './local/messagerie-offerte';
import { consentementsOfferts } from './local/mes-consentements';
import { fermerLaSession, ouvrirLaSession, restaurerLaSession, Session } from './services/session';
import {
  ECHANGES_EN_LIGNE,
  JOURNEE_EN_LIGNE,
  RECONCILIATIONS_EN_LIGNE,
  SIGNATURES_EN_LIGNE,
  TACHES_EN_LIGNE,
  VEILLE_DE_REVOCATION,
  etatDeLaSessionCourante,
  fermerLaSessionServeur,
} from './services/api';
import { effacerLAppareil } from './local/etat-de-session';
import { compterLesMessagesALire } from './local/messages-a-lire';
import { appelQuiSonne, peutRepondreIci } from './local/appel-de-l-equipe';
import { adresseDeLaVoie, codageDesTrames, ouvrirLaVoie, Prise } from './local/voie-personnelle';
import { SalleDAppel } from './composants/SalleDAppel';
import { InscriptionDeSonnerie, inscrireLAppareil, lireLeSignal, retirerLAppareil, suiteDuSignal } from './local/sonnerie-poussee';
import {
  cloreLAppelDuSysteme,
  ecouterLesGestesDuSysteme,
  mediaNatifPresent,
  passerelleDeSonnerie,
} from './services/sonnerie-de-l-appareil';
import {
  AUCUNE_CONFIGURATION_GEREE,
  ConfigurationGeree,
  etablissementPermis,
  suivreLaConfigurationGeree,
} from './geree/configuration-geree';
import { effacementSelectifDeLAppareil, sourceDeLAppareil } from './geree/source-de-l-appareil';
import { COFFRE_DES_MESURES } from './services/file-envoi';
import { TemoinDesEnvois } from './composants/TemoinDesEnvois';
import { theme } from './theme';
import { RACINE_PAR_DEFAUT } from './services/serveur';

/**
 * Point d'entrée de l'application de l'usager.
 *
 * <p>Cinq écrans, une barre d'onglets, aucune imbrication : c'est le maximum qu'une personne âgée
 * retrouve sans apprendre. Chaque écran est atteignable en un geste depuis n'importe quel autre.
 *
 * <p>La session est restaurée au démarrage. Redemander qui l'on est à chaque ouverture ferait que
 * la plupart des mesures ne seraient jamais transmises — l'application serait ouverte, refermée, et
 * la prise du jour perdue.
 */

const PERIODE_VEILLE_MS = 30_000;

/** La configuration gérée par la console MDM de l'organisme (critère 23.8, ADR-0129). */
const SOURCE_GEREE = sourceDeLAppareil();

/** Rôle qui ouvre la tournée hors ligne (lot F, ADR-0050). */
const ROLE_INTERVENANT = 'ROLE_TS_INTERVENANT';

/**
 * Racine de l'application.
 *
 * <p>Le fournisseur de zone sûre enveloppe tout, et non chaque écran : il mesure les marges du
 * système une fois et les distribue. Placé plus bas, il remesurerait à chaque changement d'écran —
 * et la barre d'onglets sauterait au moment précis où l'on vient d'appuyer dessus.
 */
export function App() {
  return (
    <SafeAreaProvider>
      <Application />
    </SafeAreaProvider>
  );
}

function Application() {
  const [session, setSession] = useState<Session | null>(null);
  const [enRestauration, setEnRestauration] = useState(true);
  const [avisDeRevocation, setAvisDeRevocation] = useState(false);
  /* US-643 : le jeton du lien d'activation qui a ouvert l'application; gardé en mémoire seulement. */
  const [jetonDActivation, setJetonDActivation] = useState<string | null>(null);
  const [geree, setGeree] = useState<ConfigurationGeree>(AUCUNE_CONFIGURATION_GEREE);
  const [configurationLue, setConfigurationLue] = useState(false);
  const [avisDEffacement, setAvisDEffacement] = useState(false);
  const [ongletActif, setOngletActif] = useState('accueil');
  /**
   * Écran poussé de l'intervenante, sans onglet à lui : les documents à signer (M07), ouverts depuis la journée, et
   * les envois (M10), ouverts par le témoin depuis tout écran. Changer d'onglet le referme.
   */
  const [ecranPousse, setEcranPousse] = useState<'signatures' | 'envois' | null>(null);
  const [messagesNonLus, setMessagesNonLus] = useState(0);
  /* Le relevé en cours, rappelé dès qu'une lecture a lieu (US-632) : la pastille n'attend pas le relevé suivant. */
  const releverMaintenant = useRef<(() => Promise<void>) | null>(null);
  const apresLecture = useCallback(() => {
    void releverMaintenant.current?.();
  }, []);
  const [fichesNonLues, setFichesNonLues] = useState(0);
  const [appelEntrant, setAppelEntrant] = useState<AppelOuvert | null>(null);
  /** L'appel auquel on vient de répondre : sa salle s'ouvre au-dessus de l'onglet courant (US-633). */
  const [appelEnCours, setAppelEnCours] = useState<AccesAUnAppel | null>(null);
  const [reponseEnCours, setReponseEnCours] = useState(false);
  /** Appels refusés ou rejoints sur ce téléphone : le relevé qui précède la réponse du serveur ne les refait pas sonner. */
  const appelsEcartes = useRef(new Set<string>());
  /** Change à chaque message écrit ou lu dans le dossier, signalé par la voie individuelle : le fil se relit. */
  const [versionDuFil, setVersionDuFil] = useState(0);
  /**
   * Message arrivé depuis le relevé précédent, tant qu'on ne l'a pas ouvert.
   *
   * <p>Distinct du compte de non-lus : celui-ci pastille l'onglet en permanence, ce qui se regarde
   * de moins en moins ; l'annonce, elle, ne paraît qu'à l'arrivée, et disparaît dès qu'on y va.
   */
  const [messageArrive, setMessageArrive] = useState<string | null>(null);
  const [ongletsOuverts, setOngletsOuverts] = useState<ReadonlySet<string> | null>(null);
  /**
   * Le proche aidant qui change de personne depuis « Mon compte » (US-553) : `undefined` hors de ce choix, `null` si la
   * liste n'a pas pu être lue, sinon les personnes que le serveur lui ouvre.
   */
  const [choixDePersonne, setChoixDePersonne] = useState<readonly UsagerAccessible[] | null | undefined>(undefined);
  /** « Mes consentements » ouvert depuis « Mon compte » (Devis 16.18); refermé à chaque nouvelle session. */
  const [consentementsOuverts, setConsentementsOuverts] = useState(false);
  /** `undefined` tant que l'offre est en route; `null` si elle n'a pas pu être lue (FONC-T06). */
  const [modulesOfferts, setModulesOfferts] = useState<ReadonlySet<string> | null | undefined>(undefined);
  /*
   * La tournée de l'intervenant vit le temps de l'application : son coffre peut n'être qu'en mémoire
   * (aucun trousseau sécurisé), et le recréer à chaque changement d'onglet perdrait la file.
   */
  const [tournee] = useState(creerLaTourneeDeLAppareil);
  /* Les personnes de la tournée, pour une tâche ponctuelle (US-589) : une fonction stable, lue à l'ouverture du formulaire. */
  const [personnesDeMaTournee] = useState(() => async () =>
    personnesDeLaTournee((await obtenirLaTournee(tournee.coffre, tournee.charger)).paquet?.dossiers));
  const disposition = useDisposition();

  /*
   * Les onglets suivent les modules de l'établissement (US-105) : relus à chaque session, oubliés à
   * la déconnexion — ceux d'une personne ne servent pas à la suivante sur le même téléphone.
   */
  useEffect(() => {
    setOngletsOuverts(null);
    if (!session) {
      return;
    }
    let vivant = true;
    void chargerLesOngletsOuverts().then((ouverts) => {
      if (vivant) {
        setOngletsOuverts(ouverts);
      }
    });
    return () => {
      vivant = false;
    };
  }, [session]);

  // Les modules offerts suivent la session de la même façon (FONC-T06).
  useEffect(() => {
    setModulesOfferts(undefined);
    if (!session) {
      return;
    }
    let vivant = true;
    void chargerLesModulesOfferts().then((offerts) => {
      if (vivant) {
        setModulesOfferts(offerts);
      }
    });
    return () => {
      vivant = false;
    };
  }, [session]);

  /*
   * Notifications poussées de l'intervenant (critère 6.5, ADR-0095) : à chaque session, l'appareil s'inscrit par son
   * jeton Expo, et l'avis « Votre tournée a changé », touché, ouvre la tournée. Un refus ou un réseau absent ne
   * bloque rien : l'avis reste lu à l'agenda.
   */
  const estIntervenant = session?.roles?.includes(ROLE_INTERVENANT) === true;
  useEffect(() => {
    if (!estIntervenant) {
      return;
    }
    const activation = activerLesNotificationsPoussees(passerelleDeLAppareil(),
      (jeton, plateforme) => enregistrerMonAppareil(jeton, plateforme), (ecran) => setOngletActif(ecran));
    return activation.arreter;
  }, [estIntervenant]);

  const messagerieOfferte = messagerieAMontrer(modulesOfferts, session?.roles);
  const fichesOffertes = moduleAMontrer(modulesOfferts, 'education');

  /*
   * Configuration gérée (critère 23.8, ADR-0129) : lue avant de restaurer la session, puis à chaque retour au premier
   * plan. Un ordre d'effacement sélectif nouveau efface les données de l'organisation — tournée, saisies en attente,
   * mesures, clés, session — et laisse l'application installée.
   */
  useEffect(() => {
    const effacement = effacementSelectifDeLAppareil(() => effacerLAppareil([
      () => tournee.coffre.effacerTout(),
      () => COFFRE_DES_MESURES.effacerTout(),
      // La session gardée désigne son serveur : c'est à lui, et à nul autre, que la fermeture est demandée.
      async () => {
        if (await restaurerLaSession()) {
          await fermerLaSessionServeur();
        }
        await fermerLaSession();
      },
    ]));
    const suivi = suivreLaConfigurationGeree(SOURCE_GEREE, effacement, (etat) => {
      setGeree(etat.configuration);
      if (etat.effacement === 'efface') {
        setSession(null);
        setAvisDEffacement(true);
        setOngletActif('accueil');
        setMessagesNonLus(0);
        setFichesNonLues(0);
        setMessageArrive(null);
        setAppelEntrant(null);
      }
    });
    void suivi.premiereLecture.then(() => setConfigurationLue(true));
    return suivi.arreter;
  }, [tournee]);

  useEffect(() => {
    if (!configurationLue) {
      return;
    }
    void (async () => {
      /*
       * Deux vérifications, dans cet ordre, et la seconde est indispensable.
       *
       * L'appareil se souvient de l'adresse du serveur et du nom affiché ; il ne détient aucun
       * secret. C'est le témoin de session, tenu par la pile réseau, qui décide si la session vit
       * encore — et il expire. Rouvrir sur les seules données locales afficherait une application
       * dont chaque écran répondrait « refusé », sans dire pourquoi.
       */
      const locale = await restaurerLaSession();
      /*
       * Une session ouverte auprès d'un autre serveur ou d'un autre établissement que ceux qu'impose désormais
       * l'organisation ne se rouvre pas : ses données s'effacent (séparation des données, ADR-0129).
       */
      if (locale && (!etablissementPermis(geree, locale.etablissement)
        || (geree.racineApi !== null && geree.racineApi !== locale.racineApi))) {
        await effacerLAppareil([() => tournee.coffre.effacerTout(), () => COFFRE_DES_MESURES.effacerTout(),
          () => fermerLaSession()]);
        setSession(null);
        setEnRestauration(false);
        return;
      }
      const etat = locale ? await etatDeLaSessionCourante() : 'inconnue';
      if (etat === 'revoquee') {
        // La veille de révocation, qui vient de l'entendre, efface l'appareil.
        setSession(null);
      } else if (etat === 'fermee') {
        await fermerLaSession();
        setSession(null);
      } else {
        // Ouverte, ou inconnue faute de réseau : hors ligne, l'application s'ouvre sur ce que l'appareil garde.
        if (locale) {
          await tournee.coffre.attribuerA(locale.identifiantUtilisateur);
        }
        setSession(locale);
      }
      setEnRestauration(false);
    })();
    // La configuration lue une fois suffit : la restauration n'a lieu qu'à l'ouverture.
  }, [tournee, configurationLue]);

  /**
   * Veille périodique : appels entrants et comptes non lus.
   *
   * <p>Par sondage, non par flux temps réel : un canal WebSocket maintenu ouvert vide la batterie
   * et se rompt à chaque passage d'un réseau à l'autre, ce qui est la situation ordinaire d'un
   * téléphone au domicile. Trente secondes suffisent pour un appel qui sonne — et la notification
   * poussée (lot 7.3) remplacera ce sondage quand elle sera en place.
   */
  useEffect(() => {
    // L'offre de modules en route, la veille attend : relever un module éteint serait refusé.
    // L'intervenant n'a ni fil, ni fiche, ni mesure à lui : ses relevés seraient refusés toutes les trente secondes.
    if (!session || estIntervenant || messagerieOfferte === null || fichesOffertes === null) {
      return;
    }
    let vivant = true;
    /*
     * `null` au premier relevé, et c'est délibéré : annoncer « 4 nouveaux messages » à l'ouverture
     * de l'application, pour des messages reçus la semaine dernière, ferait passer l'annonce pour
     * du bruit dès le deuxième jour. On n'annonce que ce qui vient d'arriver.
     */
    let compteConnu: number | null = null;

    const veiller = async () => {
      // Les appels passent par la messagerie : éteinte, aucun appel ne peut sonner.
      if (messagerieOfferte) {
        try {
          const aAnnoncer = appelQuiSonne(await appelsOuverts(), session.identifiantUtilisateur, appelsEcartes.current);
          if (vivant) {
            setAppelEntrant(aAnnoncer);
          }
        } catch {
          // Sans réseau, on ne prétend pas qu'aucun appel n'arrive : on garde l'état précédent.
        }
      }
      try {
        // Un module éteint ne compte rien : son relevé vaut une liste vide, sans requête.
        const [messages, fiches] = await Promise.all([
          messagerieOfferte ? chargerLesMessages() : Promise.resolve([]),
          fichesOffertes ? chargerLesFiches() : Promise.resolve([]),
        ]);
        if (vivant) {
          const nonLus = compterLesMessagesALire(messages, session.identifiantUtilisateur);
          setMessagesNonLus(nonLus);
          setFichesNonLues(fiches.filter((fiche) => !fiche.lueA).length);

          if (compteConnu !== null && nonLus > compteConnu) {
            const arrivees = nonLus - compteConnu;
            setMessageArrive(
              arrivees === 1
                ? 'Votre équipe vous a écrit.'
                : `Votre équipe vous a écrit ${arrivees} fois.`,
            );
          }
          compteConnu = nonLus;
        }
      } catch {
        // Idem : des compteurs inchangés valent mieux que des compteurs remis à zéro à tort.
      }
      // La file part au même rythme : le réseau qui revient est le plus souvent constaté ici.
      void viderLaFile();
    };

    releverMaintenant.current = veiller;
    void veiller();
    const minuterie = setInterval(() => void veiller(), PERIODE_VEILLE_MS);
    return () => {
      vivant = false;
      releverMaintenant.current = null;
      clearInterval(minuterie);
    };
  }, [session, estIntervenant, messagerieOfferte, fichesOffertes]);

  /*
   * Voie individuelle (US-633, ADR-0238) : un message écrit ou lu, un appel lancé ou clos dans le dossier déclenche le
   * relevé aussitôt — l'appel de l'infirmière sonne dans la seconde, non à la demi-minute. Coupée, la veille demeure.
   */
  useEffect(() => {
    if (!session || estIntervenant || !messagerieOfferte) {
      return;
    }
    const voie = ouvrirLaVoie(adresseDeLaVoie(session.racineApi), (signal) => {
      if (signal.usager !== session.identifiantUsager) {
        return;
      }
      void releverMaintenant.current?.();
      if (signal.nature !== 'APPEL') {
        setVersionDuFil((version) => version + 1);
      }
    }, {
      ouvrirUnePrise: (adresse) => new WebSocket(adresse) as unknown as Prise,
      attendre: (rappel, delai) => setTimeout(rappel, delai),
      annulerLAttente: (attente) => clearTimeout(attente as ReturnType<typeof setTimeout>),
      coder: codageDesTrames(Platform.OS),
    });
    return voie.fermer;
  }, [session, estIntervenant, messagerieOfferte]);

  /*
   * Sonnerie poussée (US-634, ADR-0251) : le téléphone s'inscrit pour que l'appel de l'équipe le fasse sonner
   * application fermée — CallKit sur iOS, avis plein écran sur Android. La poussée ne porte rien de clinique : à sa
   * réception, l'application relit les appels ouverts, comme le fait la voie individuelle.
   */
  const inscriptionDeSonnerie = useRef<InscriptionDeSonnerie | null>(null);
  useEffect(() => {
    if (!session || estIntervenant || !messagerieOfferte) {
      return;
    }
    const passerelle = passerelleDeSonnerie();
    void inscrireLAppareil(passerelle, session.identifiantUsager, (inscription) => inscrireLAppareilDeSonnerie(inscription))
      .then((inscription) => { inscriptionDeSonnerie.current = inscription; });
    return passerelle.ecouter((donnees) => {
      const signal = lireLeSignal(donnees);
      if (!signal) {
        return;
      }
      const suite = suiteDuSignal(signal, new Date(), appelsEcartes.current);
      if (suite === 'relever') {
        void releverMaintenant.current?.();
      } else if (suite === 'taire') {
        cloreLAppelDuSysteme(signal.appel);
        setAppelEntrant((courant) => (courant?.identifiant === signal.appel ? null : courant));
      }
    });
  }, [session, estIntervenant, messagerieOfferte]);

  const repondre = useCallback(async (appel: Pick<AppelOuvert, 'identifiant'>) => {
    setReponseEnCours(true);
    try {
      setAppelEnCours(await entrerDansLAppel(appel.identifiant));
      appelsEcartes.current.add(appel.identifiant);
      cloreLAppelDuSysteme(appel.identifiant);
      setAppelEntrant(null);
    } catch {
      // L'appel a pu être annulé entre-temps : le relevé suivant retire la sonnerie.
      void releverMaintenant.current?.();
    } finally {
      setReponseEnCours(false);
    }
  }, []);

  const refuser = useCallback((appel: Pick<AppelOuvert, 'identifiant'>) => {
    appelsEcartes.current.add(appel.identifiant);
    cloreLAppelDuSysteme(appel.identifiant);
    setAppelEntrant(null);
    // Un refus qui échoue (réseau) laisse l'appel finir « manqué » à son échéance : la sonnerie, elle, se tait.
    void refuserLAppel(appel.identifiant).catch(() => undefined);
  }, []);

  /* Répondre ou raccrocher sur l'écran système d'iOS (CallKit) vaut le même geste que dans l'application. */
  useEffect(() => ecouterLesGestesDuSysteme(
    (appel) => void repondre({ identifiant: appel }),
    (appel) => {
      if (!appelsEcartes.current.has(appel)) {
        refuser({ identifiant: appel });
      }
    },
  ), [repondre, refuser]);

  const finDeLAppel = useCallback(() => setAppelEnCours(null), []);
  // Une autre session, ou une autre personne suivie, ne garde pas la salle de la précédente.
  useEffect(() => setAppelEnCours(null), [session]);

  /*
   * L'avis s'éteint dès qu'on arrive sur les messages, y compris par la barre d'onglets.
   *
   * Ne l'éteindre qu'au toucher de la bannière la ferait réapparaître en quittant l'onglet, pour
   * un message déjà lu — et une annonce qui revient après coup cesse d'être crue.
   */
  useEffect(() => {
    if (ongletActif === 'messages') {
      setMessageArrive(null);
    }
  }, [ongletActif]);

  const deconnecter = useCallback(async () => {
    // Le serveur d'abord : fermer seulement côté appareil laisserait la session vivre jusqu'à son
    // expiration, et un témoin encore valide sur un téléphone prêté ouvrirait le dossier.
    /*
     * La tournée part avant la session : un dernier envoi de la file, tant que la session vit encore,
     * puis l'effacement du coffre et de sa clé (critère 16.11). Un téléphone rendu ou prêté ne garde
     * rien de la tournée de la personne précédente.
     */
    await tournee.synchroniseur.synchroniser().catch(() => undefined);
    await envoyerLesChangementsEnAttente(TACHES_EN_LIGNE, tournee.coffre).catch(() => undefined);
    await tournee.coffre.effacerTout();
    await retirerLAppareil(inscriptionDeSonnerie.current, (jeton) => retirerLAppareilDeSonnerie(jeton));
    inscriptionDeSonnerie.current = null;
    await fermerLaSessionServeur();
    await fermerLaSession();
    setSession(null);
    setChoixDePersonne(undefined);
    setConsentementsOuverts(false);
    setOngletActif('accueil');
    setMessagesNonLus(0);
    setFichesNonLues(0);
    setMessageArrive(null);
    setAppelEntrant(null);
  }, [tournee]);

  /*
   * Session révoquée par le serveur (critères 16.11 et 23.9, ADR-0118) : compte désactivé ou détruit, établissement
   * suspendu. Tout ce que l'appareil garde s'efface, saisies en attente comprises — le serveur ne les recevrait plus.
   */
  useEffect(() => VEILLE_DE_REVOCATION.ecouter(() => {
    void effacerLAppareil([
      () => tournee.coffre.effacerTout(),
      () => COFFRE_DES_MESURES.effacerTout(),
      () => fermerLaSession(),
    ]).then(() => {
      setSession(null);
      setAvisDeRevocation(true);
      setOngletActif('accueil');
      setMessagesNonLus(0);
      setFichesNonLues(0);
      setMessageArrive(null);
      setAppelEntrant(null);
    });
  }), [tournee]);

  const ouvrir = useCallback(async (choisie: Session) => {
    await tournee.coffre.attribuerA(choisie.identifiantUtilisateur);
    await ouvrirLaSession(choisie);
    VEILLE_DE_REVOCATION.sessionOuverte();
    setAvisDeRevocation(false);
    setAvisDEffacement(false);
    // Un choix de personne resté ouvert avant une révocation ou un effacement ne survit pas à la session suivante.
    setChoixDePersonne(undefined);
    setConsentementsOuverts(false);
    setSession(choisie);
  }, [tournee]);

  const changerDePersonne = useCallback(async () => {
    try {
      setChoixDePersonne(await mesAcces());
    } catch {
      setChoixDePersonne(null);
    }
  }, []);

  /*
   * Une autre personne s'ouvre comme à la connexion, sans ressaisir le mot de passe : la session est celle du proche,
   * seule la personne affichée change. Les compteurs et les annonces de la précédente ne la suivent pas.
   */
  const passerA = useCallback(async (personne: UsagerAccessible) => {
    if (!session) {
      return;
    }
    await ouvrirLaSession({ ...session, identifiantUsager: personne.usager, etablissement: personne.etablissement });
    setChoixDePersonne(undefined);
    setOngletActif('accueil');
    setMessagesNonLus(0);
    setFichesNonLues(0);
    setMessageArrive(null);
    setAppelEntrant(null);
    setSession({ ...session, identifiantUsager: personne.usager, etablissement: personne.etablissement });
  }, [session]);

  /*
   * US-643 : un lien d'activation (« vinatelesoin://activation#jeton=… », ou l'adresse web associée) ouvre l'écran
   * d'activation, au démarrage comme application déjà ouverte.
   */
  useEffect(() => {
    const retenir = (adresse: string | null) => {
      const jeton = jetonDuLien(adresse);
      if (jeton) setJetonDActivation(jeton);
    };
    void Linking.getInitialURL().then(retenir);
    const abonnement = Linking.addEventListener('url', ({ url }) => retenir(url));
    return () => abonnement.remove();
  }, []);

  if (enRestauration) {
    return (
      <SafeAreaView style={styles.racine}>
        <StatusBar style="auto" />
        <View style={styles.attente}>
          <ActivityIndicator size="large" color={theme.accent} />
          <Text style={styles.attenteTexte}>Ouverture…</Text>
        </View>
      </SafeAreaView>
    );
  }

  if (!session && jetonDActivation) {
    return (
      <SafeAreaView style={styles.racine}>
        <StatusBar style="auto" />
        <Activation
          jeton={jetonDActivation}
          racine={geree.racineApi ?? RACINE_PAR_DEFAUT}
          onTermine={() => setJetonDActivation(null)}
        />
      </SafeAreaView>
    );
  }

  if (!session) {
    return (
      <SafeAreaView style={styles.racine}>
        <StatusBar style="auto" />
        <Connexion
          racineParDefaut={RACINE_PAR_DEFAUT}
          revoquee={avisDeRevocation}
          geree={geree}
          effacee={avisDEffacement}
          onConnexion={(choisie) => void ouvrir(choisie)}
        />
      </SafeAreaView>
    );
  }

  /*
   * Le changement du mot de passe provisoire barre l'application, sans onglets.
   *
   * Tant qu'il n'est pas fait, la personne qui a ouvert le compte connaît le mot de passe et peut
   * agir au nom du titulaire — le journal l'imputerait à celui-ci. Laisser un onglet accessible
   * ferait remettre le geste à plus tard, c'est-à-dire jamais.
   */
  if (session.motDePasseAChanger) {
    return (
      <SafeAreaView style={styles.racine}>
        <StatusBar style="auto" />
        <ChangerMotDePasse
          nomAffichage={session.nomAffichage}
          onChange={() => {
            const ajour = { ...session, motDePasseAChanger: false };
            void ouvrirLaSession(ajour).then(() => setSession(ajour));
          }}
        />
      </SafeAreaView>
    );
  }

  if (choixDePersonne !== undefined) {
    return (
      <SafeAreaView style={styles.racine}>
        <StatusBar style="auto" />
        <ChoisirLaPersonne
          personnes={choixDePersonne}
          courante={session.identifiantUsager}
          onChoisir={(personne) => void passerA(personne)}
          onRevenir={() => setChoixDePersonne(undefined)}
        />
      </SafeAreaView>
    );
  }

  if (consentementsOuverts) {
    return (
      <SafeAreaView style={styles.racine}>
        <StatusBar style="auto" />
        <MesConsentements onRevenir={() => setConsentementsOuverts(false)} />
      </SafeAreaView>
    );
  }

  // Type non vide : la barre garde toujours un onglet affichable, ce qui évite un écran blanc
  // si `ongletActif` désignait une clé disparue.
  const compte: Onglet = {
    cle: 'compte',
    libelle: 'Compte',
    libelleComplet: 'Mon compte',
    icone: '👤',
    rendu: () => (
      <MonCompte
        session={session}
        onDeconnexion={() => void deconnecter()}
        onChangerDePersonne={estAccompagnant(session.roles) ? () => void changerDePersonne() : undefined}
        onOuvrirMesConsentements={
          consentementsOfferts(session.roles, session.identifiantUtilisateur, session.identifiantUsager)
            ? () => setConsentementsOuverts(true)
            : undefined
        }
      />
    ),
  };
  /*
   * L'intervenant a ses onglets à lui (ADR-0193) : les onglets de l'usager ne le concernent pas. La refonte en compte
   * cinq (Journée, Tournée, Tâches, Messages, Compte), ajoutés story par story; le serveur décide de ceux qui sont offerts.
   */
  const declaresIntervenant: readonly [Onglet, ...Onglet[]] = [
    {
      cle: 'journee',
      libelle: libellesDeLaJournee.onglet,
      libelleComplet: libellesDeLaJournee.ongletComplet,
      icone: '☀️',
      rendu: () => (ecranPousse === 'signatures'
        ? <DocumentsASigner port={SIGNATURES_EN_LIGNE} retour={() => setEcranPousse(null)} />
        : (
          <JourneeDeLIntervenante tournee={tournee} port={JOURNEE_EN_LIGNE} moi={session.identifiantUtilisateur}
            aller={setOngletActif}
            ouvrirLesSignatures={() => setEcranPousse('signatures')} />
        )),
    },
    {
      cle: 'tournee',
      libelle: libellesDeLaTournee.onglet,
      libelleComplet: libellesDeLaTournee.titre,
      icone: '🧭',
      rendu: () => <MaTournee tournee={tournee} />,
    },
    {
      cle: 'taches-intervenante',
      libelle: libellesDesTaches.onglet,
      libelleComplet: libellesDesTaches.ongletComplet,
      icone: '✅',
      rendu: () => (
        <TachesDeLIntervenante port={TACHES_EN_LIGNE} moi={session.identifiantUtilisateur} personnes={personnesDeMaTournee}
          coffre={tournee.coffre} />
      ),
    },
    {
      cle: 'messages-equipe',
      libelle: libellesDesEchanges.onglet,
      libelleComplet: libellesDesEchanges.ongletComplet,
      icone: '💬',
      rendu: () => <MessagesDeLEquipe port={ECHANGES_EN_LIGNE} coffre={tournee.coffre} />,
    },
    compte,
  ];
  const sectionsDesDocuments = (['questionnaires', 'fiches'] as const)
    .filter((section) => ongletsOuverts === null || ongletsOuverts.has(section));
  // M11 à M15 (US-594, ADR-0149) : six onglets au plus — l'accueil d'abord, les documents réunis.
  const declaresUsager: readonly [Onglet, ...Onglet[]] = [
    {
      cle: 'accueil',
      libelle: 'Accueil',
      icone: '🏠',
      rendu: () => <Accueil aller={setOngletActif} messagesNonLus={messagesNonLus}
        offerts={new Set(onglets.map((onglet) => onglet.cle))} />,
    },
    { cle: 'taches', libelle: 'Mesures', libelleComplet: 'Mes mesures', icone: '📋', rendu: () => <MesTaches /> },
    {
      cle: 'messages',
      libelle: 'Messages',
      icone: '💬',
      enAttente: messagesNonLus,
      rendu: () => <Messagerie moi={session.identifiantUtilisateur} apresLecture={apresLecture} version={versionDuFil} surAppel={setAppelEnCours}
        avecAssistant={moduleAMontrer(modulesOfferts, 'ia-assistance') === true} />,
    },
    {
      cle: 'sante',
      libelle: 'Santé',
      libelleComplet: 'Ma santé',
      icone: '🩺',
      rendu: () => <MaSanteEcran />,
    },
    {
      cle: 'documents',
      // « Documents » ne tient pas en six onglets sur 320 px; le nom dit entier ce que l'onglet réunit (2.5.3).
      libelle: 'Fiches',
      libelleComplet: 'Mes fiches et questionnaires',
      icone: '📖',
      enAttente: fichesNonLues,
      ouvertPar: ['questionnaires', 'fiches'],
      rendu: () => <MesDocuments sections={sectionsDesDocuments} fichesNonLues={fichesNonLues} />,
    },
    compte,
  ];
  const declares = session.roles?.includes(ROLE_INTERVENANT) ? declaresIntervenant : declaresUsager;

  // US-567 : la messagerie retirée à l'établissement quitte la barre de l'usager et du proche.
  const retenus = messagerieOfferte === false
    ? (declares.filter((onglet) => onglet.cle !== 'messages') as unknown as typeof declares)
    : declares;
  const onglets = ongletsOfferts(retenus, ongletsOuverts, 'compte');
  const courant = onglets.find((onglet) => onglet.cle === ongletActif) ?? onglets[0];
  const barre = <BarreDOnglets
      onglets={onglets}
      actif={courant.cle}
      onChanger={(cle) => {
        setEcranPousse(null);
        setOngletActif(cle);
      }}
    />;

  return (
    <SafeAreaView style={styles.racine}>
      <StatusBar style="auto" />

      {appelEnCours ? <SalleDAppel acces={appelEnCours} surFin={finDeLAppel} /> : null}

      {appelEntrant && !appelEnCours ? (
        /*
         * Sonne, et se répond ici dans le navigateur (US-633) et sur l'application installée qui embarque le module
         * média natif (US-634). Sans lui (Expo Go), la bannière dit où répondre — faire sonner sans dire où décrocher
         * serait pire que se taire. Refuser, lui, se fait partout, et l'infirmière l'apprend.
         */
        <View
          style={styles.appel}
          accessibilityRole="alert"
          accessibilityLiveRegion="assertive"
        >
          <Text style={styles.appelTitre}>
            {appelEntrant.avecVideo ? 'Votre équipe vous appelle en vidéo' : 'Votre équipe vous appelle'}
          </Text>
          <Text style={styles.appelTexte}>
            {peutRepondreIci(Platform.OS, mediaNatifPresent())
              ? appelEntrant.libelleNature
              : `${appelEntrant.libelleNature} — répondez depuis votre tablette ou votre ordinateur.`}
          </Text>
          <View style={styles.appelGestes}>
            {peutRepondreIci(Platform.OS, mediaNatifPresent()) ? (
              <Pressable
                style={[styles.appelBouton, styles.appelRepondre]}
                accessibilityRole="button"
                accessibilityState={{ busy: reponseEnCours, disabled: reponseEnCours }}
                disabled={reponseEnCours}
                onPress={() => void repondre(appelEntrant)}
              >
                <Text style={styles.appelRepondreTexte}>Répondre</Text>
              </Pressable>
            ) : null}
            <Pressable
              style={[styles.appelBouton, styles.appelRefuser]}
              accessibilityRole="button"
              accessibilityLabel="Refuser l'appel"
              onPress={() => refuser(appelEntrant)}
            >
              <Text style={styles.appelRefuserTexte}>Refuser</Text>
            </Pressable>
          </View>
        </View>
      ) : null}

      {messageArrive ? (
        /*
         * Annoncée, et surtout ouvrable d'un geste.
         *
         * Une pastille sur un onglet dit qu'il se passe quelque chose sans dire quoi, et laisse
         * chercher. Toucher la bannière conduit au fil : c'est le geste qu'on ferait de toute
         * façon, en une étape au lieu de deux.
         */
        <Pressable
          style={styles.avis}
          accessibilityRole="button"
          accessibilityLabel={`${messageArrive} Toucher pour aller lire vos messages.`}
          onPress={() => {
            setMessageArrive(null);
            setOngletActif('messages');
          }}
        >
          <Text style={styles.avisTitre}>Nouveau message</Text>
          <Text style={styles.avisTexte}>{messageArrive} Touchez ici pour le lire.</Text>
        </Pressable>
      ) : null}

      {/*
        * Le contenu, puis la barre : en dessous sur un appareil debout, à droite sur un téléphone
        * couché (Devis 23.6). Dans les deux cas elle vient après le contenu, à l'œil comme au
        * lecteur d'écran.
        */}
      <View style={disposition.barre === 'cote' ? styles.corpsEtRail : styles.corps}>
        <View style={styles.corps}>
          {estIntervenant ? (
            <TemoinDesEnvois file={tournee.file} suivreLeReseau={tournee.suivreLeReseau}
              ouvrir={() => setEcranPousse('envois')} />
          ) : null}
          {estIntervenant && ecranPousse === 'envois'
            ? <EnvoisEtHorsLigne tournee={tournee} port={RECONCILIATIONS_EN_LIGNE} retour={() => setEcranPousse(null)} />
            : courant.rendu()}
        </View>
        {disposition.barre === 'cote' ? barre : null}
      </View>

      {disposition.barre === 'bas' ? barre : null}
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  racine: { flex: 1, backgroundColor: theme.fond },
  corps: { flex: 1 },
  corpsEtRail: { flex: 1, flexDirection: 'row' },
  attente: { flex: 1, alignItems: 'center', justifyContent: 'center', gap: theme.espace4 },
  attenteTexte: { fontSize: theme.tailleTexte, color: theme.texteAttenue },
  appel: {
    backgroundColor: theme.vigilanceFond,
    borderBottomWidth: 3,
    borderBottomColor: theme.vigilance,
    padding: theme.espace4,
    gap: theme.espace1,
  },
  appelTitre: { fontSize: theme.tailleTexte, fontWeight: '700', color: theme.texte },
  appelTexte: { fontSize: theme.tailleTexte - 2, color: theme.texte },
  appelGestes: { flexDirection: 'row', flexWrap: 'wrap', gap: theme.espace3, marginTop: theme.espace2 },
  /* Cibles de 56 points (WCAG 2.5.8, portées au-delà de 44 pour une population âgée). */
  appelBouton: {
    minHeight: theme.cibleMinimale,
    minWidth: 120,
    paddingHorizontal: theme.espace4,
    borderRadius: theme.rayon,
    justifyContent: 'center',
    alignItems: 'center',
    borderWidth: 2,
  },
  appelRepondre: { backgroundColor: theme.accent, borderColor: theme.accent },
  appelRepondreTexte: { fontSize: theme.tailleTexte, fontWeight: '700', color: theme.texteInverse },
  appelRefuser: { backgroundColor: theme.surface, borderColor: theme.bordureControle },
  appelRefuserTexte: { fontSize: theme.tailleTexte, fontWeight: '700', color: theme.texte },
  /* Cible pleine largeur, hauteur minimale garantie : elle se touche sans viser. */
  avis: {
    minHeight: theme.cibleMinimale,
    justifyContent: 'center',
    backgroundColor: theme.succesFond,
    borderBottomWidth: 3,
    borderBottomColor: theme.accent,
    padding: theme.espace4,
    gap: theme.espace1,
  },
  avisTitre: { fontSize: theme.tailleTexte, fontWeight: '700', color: theme.texte },
  avisTexte: { fontSize: theme.tailleTexte - 2, color: theme.texte },
});
