import { useCallback, useEffect, useState } from 'react';
import { Pressable, StyleSheet, Switch, Text, View } from 'react-native';

import { GrosBouton } from '../composants/GrosBouton';
import { Colonnes, Ecran } from '../navigation';
import {
  chargerMaSante,
  chargerMesRapports,
  chargerMonConsentementDAide,
  deciderDeLAide,
  demanderMonRapport,
  ErreurApi,
} from '../services/api';
import { AllergieDeclaree, DecisionDAide, MaSante as Dossier, RapportDeSante } from '../services/contrats';
import { theme } from '../theme';

/**
 * « Ma santé » — ce que la personne suivie porte sur elle.
 *
 * <p>C'est l'écran qu'on montre à l'urgence. D'où l'ordre : <strong>les allergies d'abord</strong>,
 * en toutes lettres, puis les problèmes suivis, puis les médicaments. Une personne inconsciente ne
 * fait pas défiler ; ce qui compte doit être en haut.
 *
 * <p>Lecture seule, entièrement. Aucun bouton n'écrit au dossier — le téléphone d'une personne
 * suivie n'est pas le lieu où l'on consigne un diagnostic, et le serveur n'expose d'ailleurs
 * aucune adresse pour le faire.
 *
 * <p>Deux exceptions, qui ne touchent pas au dossier clinique : demander un rapport de santé, et
 * dire son choix sur l'aide automatisée. Le second est à elle seule, et se change à tout moment.
 */
export function MaSanteEcran() {
  const [dossier, setDossier] = useState<Dossier | null>(null);
  const [rapports, setRapports] = useState<readonly RapportDeSante[]>([]);
  const [decision, setDecision] = useState<DecisionDAide | null>(null);
  const [message, setMessage] = useState<string | null>(null);
  const [indisponible, setIndisponible] = useState(false);
  const [choixReserve, setChoixReserve] = useState(false);
  const [enDemande, setEnDemande] = useState(false);

  const rafraichir = useCallback(async () => {
    try {
      const [santé, mesRapports] = await Promise.all([chargerMaSante(), chargerMesRapports()]);
      setDossier(santé);
      setRapports(mesRapports);
      setIndisponible(false);
    } catch {
      setIndisponible(true);
      return;
    }
    // Le choix sur l'aide automatisée est à la personne suivie seule : un proche reçoit 403, et le dossier qu'il a le
    // droit de lire ne doit pas disparaître pour autant (constat sur l'API OVH, 2026-12-07).
    try {
      setDecision(await chargerMonConsentementDAide());
      setChoixReserve(false);
    } catch (erreur) {
      setDecision(null);
      setChoixReserve(erreur instanceof ErreurApi && erreur.statut === STATUT_INTERDIT);
    }
  }, []);

  useEffect(() => {
    void rafraichir();
  }, [rafraichir]);

  const changerLAccord = useCallback(
    async (accorde: boolean) => {
      if (!decision) {
        return;
      }
      try {
        setDecision(await deciderDeLAide(accorde, accorde && decision.autoriseLeRedacteurDistant));
        setMessage('Votre choix a été enregistré.');
      } catch {
        setMessage("Votre choix n'a pas pu être enregistré. Réessayez dans un moment.");
      }
    },
    [decision],
  );

  const changerLeDistant = useCallback(
    async (autorise: boolean) => {
      if (!decision) {
        return;
      }
      try {
        setDecision(await deciderDeLAide(decision.accorde, autorise));
        setMessage('Votre choix a été enregistré.');
      } catch {
        setMessage("Votre choix n'a pas pu être enregistré. Réessayez dans un moment.");
      }
    },
    [decision],
  );

  const demander = useCallback(async () => {
    setEnDemande(true);
    try {
      const accuse = await demanderMonRapport();
      setMessage(accuse.message);
      setRapports(await chargerMesRapports());
    } catch {
      setMessage(
        "Le rapport n'a pas pu être demandé pour l'instant. Vous pouvez réessayer plus tard.",
      );
    } finally {
      setEnDemande(false);
    }
  }, []);

  if (indisponible) {
    return (
      <Ecran titre="Ma santé">
        <Text style={styles.horsLigne}>
          Vos informations de santé ne sont pas accessibles pour le moment. Elles réapparaîtront
          dès que la connexion sera rétablie.
        </Text>
      </Ecran>
    );
  }

  return (
    <Ecran titre="Ma santé" sansControle={choixReserve}>
      {message ? (
        <Text accessibilityLiveRegion="polite" style={styles.message}>
          {message}
        </Text>
      ) : null}

      {/*
        * Côte à côte sur une tablette couchée, les unes sous les autres ailleurs (Devis 23.6). Les
        * allergies restent le premier bloc lu : en haut à gauche, comme en haut sur le téléphone.
        */}
      <Colonnes>
        <View style={styles.bloc}>
          <Text accessibilityRole="header" style={styles.section}>
            Mes allergies
          </Text>
          {dossier && dossier.allergies.allergies.length > 0 ? (
            dossier.allergies.allergies.map((allergie) => (
              <View key={allergie.identifiant} style={[styles.carte, criticiteStyle(allergie)]}>
                <Text style={styles.titreLigne}>{allergie.substance}</Text>
                {/* Le libellé accompagne toujours la couleur : à l'urgence, on lit, on ne devine pas. */}
                <Text style={styles.criticite}>{allergie.criticiteLibelle}</Text>
                {allergie.reaction ? <Text style={styles.detail}>{allergie.reaction}</Text> : null}
              </View>
            ))
          ) : (
            <Text style={styles.vide}>
              {dossier?.allergies.statut.libelle ?? 'Vos informations se chargent…'}
            </Text>
          )}
        </View>
        <View style={styles.bloc}>
          <Text accessibilityRole="header" style={styles.section}>
            Mes problèmes de santé suivis
          </Text>
          {dossier && dossier.problemes.filter((probleme) => probleme.actif).length > 0 ? (
            dossier.problemes
              .filter((probleme) => probleme.actif)
              .map((probleme) => (
                <View key={probleme.identifiant} style={styles.carte}>
                  <Text style={styles.titreLigne}>{probleme.libelle}</Text>
                  <Text style={styles.detail}>
                    Constaté le {new Date(probleme.constateA).toLocaleDateString('fr-CA')}
                  </Text>
                </View>
              ))
          ) : (
            <Text style={styles.vide}>Aucun problème de santé consigné par votre équipe de soins.</Text>
          )}
        </View>
        <View style={styles.bloc}>
          <Text accessibilityRole="header" style={styles.section}>
            Mes médicaments
          </Text>
          {dossier && dossier.medication.filter((ligne) => ligne.active).length > 0 ? (
            dossier.medication
              .filter((ligne) => ligne.active)
              .map((ligne) => (
                <View key={ligne.identifiant} style={styles.carte}>
                  <Text style={styles.titreLigne}>{ligne.denomination}</Text>
                  <Text style={styles.detail}>
                    {ligne.posologie} — {ligne.voieLibelle}
                  </Text>
                </View>
              ))
          ) : (
            <Text style={styles.vide}>Aucun médicament consigné par votre équipe de soins.</Text>
          )}
        </View>
        <View style={styles.bloc}>
          <Text accessibilityRole="header" style={styles.section}>
            Mes dernières consultations
          </Text>
          {dossier && dossier.consultations.length > 0 ? (
            dossier.consultations.slice(0, 5).map((consultation) => (
              <View key={consultation.identifiant} style={styles.carte}>
                <Text style={styles.titreLigne}>{consultation.typeLibelle}</Text>
                <Text style={styles.detail}>
                  {consultation.motif} — {new Date(consultation.realiseeA).toLocaleDateString('fr-CA')}
                </Text>
                {consultation.suite ? (
                  <Text style={styles.detail}>Ce qui a été décidé : {consultation.suite}</Text>
                ) : null}
              </View>
            ))
          ) : (
            <Text style={styles.vide}>Aucune consultation consignée.</Text>
          )}
        </View>
      </Colonnes>

      <Text accessibilityRole="header" style={styles.section}>
        Mon rapport de santé
      </Text>
      <Text style={styles.explication}>
        Après avoir répondu à un questionnaire, vous pouvez demander un rapport. Votre équipe de
        soins le relit avant qu'il ne s'affiche ici.
      </Text>

      {decision?.lectureActuellementPossible ? (
        <GrosBouton
          libelle={enDemande ? 'Demande en cours…' : 'Demander un rapport de santé'}
          onPress={() => void demander()}
        />
      ) : (
        <Text style={styles.vide}>{choixReserve ? CHOIX_RESERVE : raisonSansRapport(decision)}</Text>
      )}

      {rapports.map((rapport) => (
        <View key={rapport.identifiant} style={styles.rapport}>
          <Text style={styles.titreLigne}>{rapport.niveauLibelle}</Text>
          <Text style={styles.detail}>{rapport.resume}</Text>
          {rapport.recommandations.map((suite) => (
            <Text key={suite.libelle} style={styles.suite}>
              • {suite.libelle}
            </Text>
          ))}
          <Text style={styles.relu}>
            Relu par {rapport.reluPar}
            {rapport.commentaireDuRelecteur ? ` — « ${rapport.commentaireDuRelecteur} »` : ''}
          </Text>
        </View>
      ))}
      {rapports.length === 0 ? (
        <Text style={styles.vide}>Aucun rapport relu pour l'instant.</Text>
      ) : null}

      <Text accessibilityRole="header" style={styles.section}>
        Mon choix sur l'aide automatisée
      </Text>
      <Text style={styles.explication}>
        Une aide automatisée peut relire vos mesures et vos réponses pour aider votre équipe de
        soins. C'est vous qui décidez, et vous pouvez changer d'avis quand vous voulez.
      </Text>

      {decision ? (
        <>
          <View style={styles.choix}>
            <Switch
              accessibilityLabel="J'accepte qu'une aide automatisée relise mon dossier"
              value={decision.accorde}
              onValueChange={(valeur) => void changerLAccord(valeur)}
            />
            <Text style={styles.choixTexte}>
              J'accepte qu'une aide automatisée relise mon dossier.
            </Text>
          </View>

          <View style={styles.choix}>
            <Switch
              accessibilityLabel="J'accepte que mes données soient relues hors de mon établissement"
              disabled={!decision.accorde}
              value={decision.autoriseLeRedacteurDistant}
              onValueChange={(valeur) => void changerLeDistant(valeur)}
            />
            <Text style={styles.choixTexte}>
              J'accepte aussi que mes données, sans mon nom ni mon numéro d'assurance maladie,
              soient relues hors de mon établissement.
            </Text>
          </View>

          <Text style={styles.relu}>
            {decision.sollicite && decision.decideA
              ? `Dernière décision enregistrée le ${new Date(decision.decideA).toLocaleDateString('fr-CA')}.`
              : "Aucune décision n'a encore été enregistrée."}
          </Text>
        </>
      ) : null}
    </Ecran>
  );
}

const STATUT_INTERDIT = 403;

const CHOIX_RESERVE = 'Seule la personne suivie peut demander un rapport de santé et choisir pour l’aide automatisée. '
  + 'Les rapports déjà relus par l’équipe restent ci-dessous.';

/**
 * Pourquoi aucun rapport ne peut être demandé. L'établissement non autorisé à l'IA passe en premier
 * (FONC-S13) : sinon la personne lirait qu'elle a refusé, ce qu'elle n'a pas fait.
 */
function raisonSansRapport(decision: DecisionDAide | null): string {
  if (decision?.empechementDeLAutorisationIa) {
    return "Votre établissement n'offre pas en ce moment les rapports rédigés par intelligence artificielle. "
      + 'Les rapports déjà relus par votre équipe restent ci-dessous.';
  }
  if (decision && !decision.sollicite) {
    return "Votre équipe de soins ne vous a pas encore posé la question de l'aide automatisée.";
  }
  return 'Vous avez refusé cette aide. Vous pouvez changer d’avis ci-dessous.';
}

function criticiteStyle(allergie: AllergieDeclaree) {
  if (!allergie.opposable) {
    return styles.carteNeutre;
  }
  if (allergie.gravite >= 4) {
    return styles.carteCritique;
  }
  if (allergie.gravite === 3) {
    return styles.carteGrave;
  }
  return styles.carteAttention;
}

const styles = StyleSheet.create({
  bloc: { gap: theme.espace4 },
  section: {
    fontSize: theme.tailleTitre,
    fontWeight: '700',
    color: theme.texte,
    marginTop: theme.espace5,
    marginBottom: theme.espace2,
  },
  carte: {
    padding: theme.espace4,
    borderRadius: theme.rayon,
    borderWidth: 1,
    borderColor: theme.bordure,
    backgroundColor: theme.surface,
    marginBottom: theme.espace2,
  },
  // Un liseré épais à gauche plutôt qu'un fond coloré : le contraste du texte reste celui du
  // thème, calculé une fois, et ne dépend pas de la couleur de gravité.
  carteCritique: { borderLeftWidth: 6, borderLeftColor: theme.critique },
  carteGrave: { borderLeftWidth: 6, borderLeftColor: theme.urgente },
  carteAttention: { borderLeftWidth: 6, borderLeftColor: theme.vigilance },
  carteNeutre: { borderLeftWidth: 6, borderLeftColor: theme.bordure },
  titreLigne: {
    fontSize: theme.tailleTexte,
    fontWeight: '700',
    color: theme.texte,
  },
  criticite: {
    marginTop: 2,
    fontSize: theme.tailleTexte,
    fontWeight: '600',
    color: theme.texteAttenue,
  },
  detail: {
    marginTop: 4,
    fontSize: theme.tailleTexte,
    color: theme.texteAttenue,
  },
  explication: {
    fontSize: theme.tailleTexte,
    color: theme.texteAttenue,
    marginBottom: theme.espace4,
  },
  vide: {
    fontSize: theme.tailleTexte,
    color: theme.texteAttenue,
    marginBottom: theme.espace2,
  },
  message: {
    padding: theme.espace4,
    borderRadius: theme.rayon,
    backgroundColor: theme.succesFond,
    color: theme.succes,
    fontSize: theme.tailleTexte,
    marginBottom: theme.espace4,
  },
  horsLigne: {
    fontSize: theme.tailleTexte,
    color: theme.texteAttenue,
  },
  rapport: {
    padding: theme.espace4,
    borderRadius: theme.rayon,
    borderLeftWidth: 6,
    borderLeftColor: theme.accent,
    backgroundColor: theme.surfaceAttenuee,
    marginBottom: theme.espace2,
  },
  suite: {
    marginTop: 4,
    fontSize: theme.tailleTexte,
    color: theme.texte,
  },
  relu: {
    marginTop: theme.espace2,
    fontSize: theme.tailleTexte - 3,
    color: theme.texteAttenue,
  },
  choix: {
    flexDirection: 'row',
    alignItems: 'flex-start',
    gap: theme.espace4,
    // 44 px de haut : la cible d'un interrupteur seul est trop petite pour une main âgée.
    minHeight: 44,
    marginBottom: theme.espace4,
  },
  choixTexte: {
    flex: 1,
    fontSize: theme.tailleTexte,
    color: theme.texte,
  },
});
