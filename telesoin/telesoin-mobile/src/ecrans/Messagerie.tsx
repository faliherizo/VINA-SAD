import { useCallback, useEffect, useState } from 'react';
import { Platform, StyleSheet, Text, TextInput, View } from 'react-native';

import { GrosBouton } from '../composants/GrosBouton';
import { Assistant } from './Assistant';
import { Ecran } from '../navigation';
import {
  AccesAUnAppel,
  appelerMonEquipe,
  chargerLesCorrespondants,
  chargerLesMessages,
  envoyerUnMessage,
  marquerLu,
  naturesDAppel,
} from '../services/api';
import { estALire, lireCeQuiAttend } from '../local/messages-a-lire';
import { accuseDeLecture, natureOuverteALUsager, peutRepondreIci } from '../local/appel-de-l-equipe';
import { mediaNatifPresent } from '../services/sonnerie-de-l-appareil';
import { Correspondant, Message } from '../services/contrats';
import { theme } from '../theme';

/**
 * Échanges avec l'équipe de soins.
 *
 * <p>Le fil est celui du <strong>dossier</strong>, partagé avec l'équipe — non une conversation
 * privée avec une personne. Un échange privé entre l'usager et une seule infirmière soustrairait au
 * reste de l'équipe une information clinique, ce qui est l'inverse de ce qu'un dossier doit faire.
 * L'écran le dit, plutôt que de le laisser deviner.
 *
 * <p>Un message envoyé ne se modifie ni ne s'efface : il fait partie du dossier. C'est écrit sous
 * le champ de saisie, avant l'envoi et non après.
 */
interface Proprietes {
  readonly avecAssistant: boolean;
  readonly moi: string;
  /** Appelé quand des messages viennent d'être lus : la pastille de l'onglet se relève aussitôt (US-632). */
  readonly apresLecture?: () => void;
  /** Change quand un message est écrit ou lu dans le dossier (voie individuelle, US-633) : le fil se relit. */
  readonly version?: number;
  /** L'appel que l'usager vient d'ouvrir : sa salle s'ouvre (US-633). Absent, « Appeler mon équipe » ne s'offre pas. */
  readonly surAppel?: (acces: AccesAUnAppel) => void;
}

export function Messagerie({ avecAssistant, moi, apresLecture, version = 0, surAppel }: Proprietes) {
  const [messages, setMessages] = useState<readonly Message[]>([]);
  const [redaction, setRedaction] = useState('');
  const [enEnvoi, setEnEnvoi] = useState(false);
  const [indisponible, setIndisponible] = useState(false);
  const [correspondants, setCorrespondants] = useState<readonly Correspondant[]>([]);
  const [assistantOuvert, setAssistantOuvert] = useState(false);
  /** La nature sous laquelle l'usager peut appeler; `null` : aucun appel à son initiative ici. */
  const [natureDeLAppel, setNatureDeLAppel] = useState<string | null>(null);
  const [appelEnOuverture, setAppelEnOuverture] = useState(false);
  const [appelImpossible, setAppelImpossible] = useState(false);
  const appelOffert = surAppel !== undefined && peutRepondreIci(Platform.OS, mediaNatifPresent());

  useEffect(() => {
    if (!appelOffert) {
      return;
    }
    let vivant = true;
    naturesDAppel()
      .then((natures) => vivant && setNatureDeLAppel(natureOuverteALUsager(natures)))
      .catch(() => undefined);
    return () => {
      vivant = false;
    };
  }, [appelOffert]);

  const appeler = async (nature: string) => {
    setAppelEnOuverture(true);
    setAppelImpossible(false);
    try {
      surAppel?.(await appelerMonEquipe(nature));
    } catch {
      setAppelImpossible(true);
    } finally {
      setAppelEnOuverture(false);
    }
  };

  const rafraichir = useCallback(async () => {
    try {
      const charges = await chargerLesMessages();
      setMessages(charges);
      setIndisponible(false);
      // Affichés, donc lus (US-632) : la pastille de l'onglet tombe sans attendre le relevé suivant.
      const lus = await lireCeQuiAttend(charges, moi, marquerLu);
      if (lus.size > 0) {
        setMessages(charges.map((message) => (lus.has(message.identifiant) ? { ...message, lu: true } : message)));
        apresLecture?.();
      }
      // Accessoire au fil : son échec ne doit pas faire croire à une messagerie hors service.
      try {
        setCorrespondants(await chargerLesCorrespondants());
      } catch {
        setCorrespondants([]);
      }
    } catch {
      setIndisponible(true);
    }
  }, [moi, apresLecture]);

  useEffect(() => {
    void rafraichir();
  }, [rafraichir, version]);

  const envoyer = async () => {
    const contenu = redaction.trim();
    if (!contenu) {
      return;
    }
    setEnEnvoi(true);
    try {
      await envoyerUnMessage(contenu);
      setRedaction('');
      await rafraichir();
    } catch {
      // Un message qui n'est pas parti reste dans le champ : le vider ferait croire à un envoi,
      // et l'usager n'aurait aucun moyen de récupérer ce qu'il venait d'écrire.
      setIndisponible(true);
    } finally {
      setEnEnvoi(false);
    }
  };

  return (
    <Ecran titre="Messages">
      <Text style={styles.precision}>
        Vos messages restent dans l'application et sont partagés avec votre équipe de soins. Rien
        n'est échangé en privé à l'insu des autres.
      </Text>

      {indisponible ? (
        // Annoncé (US-552) : le message écrit n'est pas parti, et il ne partira pas seul — il attend dans le champ.
        <Text style={styles.avertissement} accessibilityRole="alert">
          Le réseau ne répond pas. Vos anciens messages restent lisibles. Ce que vous écrivez reste
          dans le champ : touchez « Envoyer » de nouveau quand le réseau sera revenu.
        </Text>
      ) : null}

      {/*
        * L'assistant vit ici, non dans un onglet à lui.
        *
        * Sa porte de sortie mène de toute façon à cette messagerie : dès qu'une question touche la
        * santé, il passe la main à l'équipe et le message atterrit dans le fil ci-dessous. Un
        * septième onglet aurait par ailleurs réduit chacun à quarante-deux points et coupé trois
        * libellés — l'essai de mise en page l'a refusé, et il avait raison.
        */}
      {/* FONC-T06 : sans le module d'assistance IA, ni bouton ni panneau — rien qui serait refusé. */}
      {!avecAssistant ? null : assistantOuvert ? (
        <View style={styles.assistant}>
          <Assistant onFerme={() => setAssistantOuvert(false)} onMessageEnvoye={() => void rafraichir()} />
        </View>
      ) : (
        <GrosBouton
          libelle="Une question ? Demander à l'aide automatisée"
          variante="efface"
          onPress={() => setAssistantOuvert(true)}
        />
      )}

      {/*
        * Qui lira ce message, dit avant de l'écrire.
        *
        * Un fil de messagerie ne montre que ceux qui ont déjà parlé. Écrire sans savoir qui reçoit,
        * c'est soit se taire par prudence, soit dire à toute une équipe ce qu'on aurait confié à
        * une personne. La liste vient du serveur : c'est le consentement, non le téléphone, qui
        * décide qui en fait partie.
        */}
      {correspondants.length > 0 ? (
        <View style={styles.correspondants}>
          <Text style={styles.correspondantsTitre} accessibilityRole="header">
            Qui vous lit
          </Text>
          {correspondants.map((personne) => (
            <Text key={personne.identifiant} style={styles.correspondant}>
              {personne.nomAffichage} — {personne.libelleProfession ?? personne.libelleRole}
              {personne.enLigne ? ' · en ligne' : ''}
            </Text>
          ))}
        </View>
      ) : null}

      {appelOffert && natureDeLAppel ? (
        // US-633 : l'usager appelle son équipe; l'infirmière en est avisée où qu'elle soit dans l'application.
        <View style={styles.redaction}>
          <GrosBouton libelle="Appeler mon équipe" variante="efface" enCours={appelEnOuverture}
            onPress={() => void appeler(natureDeLAppel)} />
          {appelImpossible ? (
            <Text style={styles.avertissement} accessibilityRole="alert">
              L'appel n'a pas pu s'ouvrir. Écrivez à votre équipe ci-dessous : elle vous rappellera.
            </Text>
          ) : null}
        </View>
      ) : null}

      {messages.length === 0 ? (
        <Text style={styles.precision}>Aucun message pour l'instant.</Text>
      ) : (
        messages.map((message) => (
          <View key={message.identifiant} style={styles.message}>
            <Text style={styles.auteur}>{message.libelleRoleAuteur}</Text>
            <Text style={styles.contenu}>{message.contenu}</Text>
            <Text style={styles.date}>{formaterLaDate(message.envoyeA)}</Text>
            {accuseDeLecture(message) ? (
              // Accusé de lecture (US-633) : « lu » dit que l'équipe a lu ce message de son côté du fil.
              <Text style={styles.accuse}>{accuseDeLecture(message)}</Text>
            ) : null}
            {estALire(message, moi) ? (
              <GrosBouton
                libelle="Marquer comme lu"
                nomAccessible={`Marquer comme lu le message de ${message.libelleRoleAuteur} du ${formaterLaDate(message.envoyeA)}`}
                variante="efface"
                onPress={() => {
                  void marquerLu(message.identifiant).then(rafraichir).catch(() => undefined);
                }}
              />
            ) : null}
          </View>
        ))
      )}

      <View style={styles.redaction}>
        <Text style={styles.etiquette}>Écrire à mon équipe</Text>
        <TextInput
          accessibilityLabel="Nouveau message"
          style={styles.champ}
          value={redaction}
          onChangeText={setRedaction}
          multiline
          numberOfLines={4}
        />
        <Text style={styles.precision}>
          Un message envoyé ne peut être ni modifié ni supprimé : il fait partie de votre dossier.
        </Text>
        <GrosBouton
          libelle="Envoyer"
          onPress={() => void envoyer()}
          enCours={enEnvoi}
          desactive={redaction.trim().length === 0}
        />
      </View>

      <Text style={styles.urgence}>
        En cas d'urgence, composez le 911. Cette messagerie ne remplace pas un appel.
      </Text>
    </Ecran>
  );
}

function formaterLaDate(valeur: string): string {
  const date = new Date(valeur);
  return Number.isNaN(date.getTime()) ? valeur : date.toLocaleString('fr-CA');
}

const styles = StyleSheet.create({
  assistant: {
    borderWidth: 1,
    borderColor: theme.bordure,
    borderRadius: theme.rayon,
    marginBottom: theme.espace4,
  },
  correspondants: {
    backgroundColor: theme.surfaceAttenuee,
    borderRadius: theme.rayon,
    padding: theme.espace4,
    marginBottom: theme.espace4,
  },
  correspondantsTitre: {
    fontSize: theme.tailleTexte,
    fontWeight: '700',
    color: theme.texte,
    marginBottom: theme.espace2,
  },
  correspondant: { fontSize: theme.tailleTexte, color: theme.texteAttenue, marginBottom: theme.espace1 },
  precision: { fontSize: theme.tailleTexte - 2, color: theme.texteAttenue },
  avertissement: {
    fontSize: theme.tailleTexte - 1,
    color: theme.vigilance,
    backgroundColor: theme.vigilanceFond,
    padding: theme.espace3,
    borderRadius: theme.rayon,
  },
  message: {
    backgroundColor: theme.surface,
    borderRadius: theme.rayon,
    borderWidth: 1,
    borderColor: theme.bordure,
    padding: theme.espace4,
    gap: theme.espace2,
  },
  auteur: { fontSize: theme.tailleTexte - 2, color: theme.accent, fontWeight: '700' },
  contenu: { fontSize: theme.tailleTexte, color: theme.texte },
  date: { fontSize: theme.tailleTexte - 4, color: theme.texteDiscret },
  accuse: { fontSize: theme.tailleTexte - 4, color: theme.texteAttenue, fontStyle: 'italic' },
  redaction: { gap: theme.espace2 },
  etiquette: { fontSize: theme.tailleTexte, color: theme.texte, fontWeight: '600' },
  champ: {
    minHeight: 110,
    borderWidth: 2,
    borderColor: theme.bordureControle,
    borderRadius: theme.rayon,
    padding: theme.espace3,
    fontSize: theme.tailleTexte,
    color: theme.texte,
    backgroundColor: theme.surface,
    textAlignVertical: 'top',
  },
  urgence: { fontSize: theme.tailleTexte - 2, color: theme.texte, fontWeight: '600' },
});
