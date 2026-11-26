import { useState } from 'react';
import { Pressable, ScrollView, StyleSheet, Text, TextInput, View } from 'react-native';

import { GrosBouton } from '../composants/GrosBouton';
import { Ecran, useContenuBorne } from '../navigation';
import {
  AUCUNE_CONFIGURATION_GEREE,
  ConfigurationGeree,
  etablissementPermis,
  libellesDeLaConfigurationGeree,
  racineEnVigueur,
  refusADire,
  refusDEtablissement,
} from '../geree/configuration-geree';
import { acheverAvecLeSecondFacteur, fermerLaSessionServeur, mesAcces, ouvrirUneSession } from '../services/api';
import { UsagerAccessible, VueSession } from '../services/contrats';
import { preparerLIdentite, Session } from '../services/session';
import { theme } from '../theme';

/**
 * Ouverture de session.
 *
 * <p>Un identifiant, un mot de passe, et rien d'autre. L'écran précédent proposait de choisir un
 * profil de démonstration sans vérifier quoi que ce soit ; il annonçait honnêtement ce qu'il était,
 * mais il rendait l'application <strong>inutilisable contre un serveur réel</strong> — l'identité
 * voyageait dans des en-têtes que la production refuse.
 *
 * <p>Le mot de passe n'est jamais conservé, et la réponse du serveur non plus : c'est un témoin
 * <em>HttpOnly</em>, illisible par le code de l'application, qui porte la session d'une requête à
 * l'autre. Une personne âgée ne ressaisit donc pas son mot de passe chaque matin, sans qu'aucun
 * secret ne dorme sur l'appareil.
 *
 * <p>Un accompagnant choisit ensuite <strong>qui</strong> il accompagne, et cette liste vient du
 * serveur. Fixer la personne d'avance faisait entrer dans une application dont chaque écran était
 * refusé : c'est le consentement, non le rôle, qui ouvre un dossier — un membre du personnel d'une
 * résidence sans consentement ne doit rien voir, et il vaut mieux le lui dire à la porte que
 * derrière cinq onglets vides.
 */

/**
 * Rôles qui entrent sans choisir une personne : l'usagère ouvre son propre dossier, l'intervenant sa tournée
 * (ADR-0050). Les autres accompagnent quelqu'un.
 */
const ROLES_SANS_ACCOMPAGNEMENT: readonly string[] = ['ROLE_TS_USAGER', 'ROLE_TS_INTERVENANT'];

interface Proprietes {
  readonly racineParDefaut: string;
  readonly onConnexion: (session: Session) => void;
  /** Vrai si le serveur vient de révoquer la session, et l'appareil d'être effacé. */
  readonly revoquee?: boolean;
  /** Ce que la console MDM de l'organisme impose (critère 23.8, ADR-0129); rien par défaut. */
  readonly geree?: ConfigurationGeree;
  /** Vrai si un ordre d'effacement sélectif de l'organisme vient d'être appliqué. */
  readonly effacee?: boolean;
}

export function Connexion({
  racineParDefaut, onConnexion, revoquee = false, geree = AUCUNE_CONFIGURATION_GEREE, effacee = false,
}: Proprietes) {
  // Bornée et centrée sur tablette ou téléphone couché (Devis 23.6).
  const borne = useContenuBorne();
  const [racine, setRacine] = useState(racineParDefaut);
  const [identifiant, setIdentifiant] = useState('');
  const [motDePasse, setMotDePasse] = useState('');
  const [adresseVisible, setAdresseVisible] = useState(false);
  const [enCours, setEnCours] = useState(false);
  const [accompagnement, setAccompagnement] = useState<VueSession | null>(null);
  const [accessibles, setAccessibles] = useState<readonly UsagerAccessible[]>([]);
  const [echec, setEchec] = useState<string | null>(null);
  const [secondFacteurAttendu, setSecondFacteurAttendu] = useState(false);
  const [parCodeDeSecours, setParCodeDeSecours] = useState(false);
  const [code, setCode] = useState('');

  // L'adresse imposée par l'organisation prime sur celle que la personne saisirait (ADR-0129).
  const adresse = racineEnVigueur(geree, racine.trim().replace(/\/+$/, ''));

  const continuer = async () => {
    setEnCours(true);
    setEchec(null);
    try {
      /*
       * L'adresse est fixée avant l'appel : la session s'ouvre auprès d'un serveur, et il faut
       * savoir lequel avant de lui parler. Les champs d'identité restent vides — c'est le témoin
       * que le serveur posera qui les remplacera.
       */
      preparerLIdentite({
        racineApi: adresse,
        identifiantUtilisateur: '',
        identifiantUsager: '',
        etablissement: '',
      });

      const session = await ouvrirUneSession(identifiant.trim(), motDePasse);

      /*
       * Le mot de passe est juste, la session ne l'est pas encore.
       *
       * Le serveur n'a rien rendu — ni nom, ni rôles, ni établissement —, et poursuivre ici ferait
       * entrer dans une application dont chaque écran serait refusé. Le mot de passe est effacé
       * dans tous les cas : il n'a plus rien à faire en mémoire, et surtout pas pendant qu'on
       * attend un code.
       */
      setMotDePasse('');
      if (session.secondFacteurExige) {
        setSecondFacteurAttendu(true);
        return;
      }

      await poursuivreAvec(session);
    } catch (echecDeConnexion) {
      setEchec(
        echecDeConnexion instanceof Error
          ? echecDeConnexion.message
          : "La connexion n'a pas abouti.",
      );
    } finally {
      setEnCours(false);
    }
  };

  /**
   * Ce qui suit une authentification aboutie, quelle qu'en soit l'étape.
   *
   * <p>Écrit une seule fois : la connexion aboutit par le mot de passe seul ou par le code, et
   * deux copies de cette suite auraient fini par diverger — l'une des deux oubliant, par exemple,
   * de demander qui l'on accompagne.
   */
  const poursuivreAvec = async (session: VueSession) => {
    /*
     * Appareil réservé à un établissement par la console MDM : un compte d'ailleurs n'y ouvre pas de session, et le
     * serveur la ferme aussitôt — les données de deux organisations ne se côtoient pas sur le même appareil.
     */
    if (!etablissementPermis(geree, session.etablissement)) {
      await fermerLaSessionServeur();
      setEchec(refusDEtablissement(geree));
      return;
    }
    const identite = {
      racineApi: adresse,
      identifiantUtilisateur: session.identifiant,
      identifiantUsager: session.identifiant,
      etablissement: session.etablissement,
      roles: session.roles,
    };

    if (session.roles.some((role) => ROLES_SANS_ACCOMPAGNEMENT.includes(role))) {
      // L'usagère ouvre son propre dossier : l'identité métier rendue par le serveur *est*
      // l'identifiant de son dossier. L'intervenant n'en ouvre aucun : ses dossiers sont ceux de sa tournée.
      preparerLIdentite(identite);
      onConnexion({
        ...identite,
        nomAffichage: session.nomAffichage,
        motDePasseAChanger: session.motDePasseAChanger,
      });
      return;
    }

    // Le second temps : demander au serveur qui ce compte a le droit d'accompagner.
    preparerLIdentite(identite);
    setAccessibles(await mesAcces());
    setAccompagnement(session);
  };

  const confirmerLeCode = async () => {
    setEnCours(true);
    setEchec(null);
    try {
      const session = await acheverAvecLeSecondFacteur(code.trim(), parCodeDeSecours);
      setCode('');
      setSecondFacteurAttendu(false);
      await poursuivreAvec(session);
    } catch (refus) {
      setEchec(refus instanceof Error ? refus.message : "Ce code ne convient pas.");
    } finally {
      setEnCours(false);
    }
  };

  if (secondFacteurAttendu) {
    /*
     * La seconde étape *remplace* la première, elle ne s'y ajoute pas.
     *
     * Laisser le mot de passe à l'écran inviterait à le ressaisir devant un formulaire qui ne
     * l'attend plus, et à conclure à une panne quand rien ne se passe.
     */
    return (
      <ScrollView style={styles.ecran} contentContainerStyle={[styles.contenu, borne]}>
        <Text accessibilityRole="header" style={styles.titre}>
          Votre code de sécurité
        </Text>
        <Text style={styles.precision}>
          {parCodeDeSecours
            ? "Entrez l'un des codes de secours que votre équipe vous a remis. Chacun ne sert qu'une fois."
            : "Ouvrez votre application d'authentification et recopiez le code affiché."}
        </Text>

        <View style={styles.champBloc}>
          <Text style={styles.etiquette} nativeID="etiquette-code">
            {parCodeDeSecours ? 'Code de secours' : 'Code à six chiffres'}
          </Text>
          <TextInput
            accessibilityLabelledBy="etiquette-code"
            accessibilityLabel={parCodeDeSecours ? 'Code de secours' : 'Code à six chiffres'}
            style={styles.champ}
            value={code}
            onChangeText={setCode}
            // Le pavé numérique pour six chiffres, le clavier complet pour un code de secours :
            // celui-ci porte des lettres, et un pavé numérique le rendrait impossible à saisir.
            keyboardType={parCodeDeSecours ? 'default' : 'number-pad'}
            autoCapitalize="characters"
            autoCorrect={false}
            textContentType="oneTimeCode"
            autoComplete="one-time-code"
            onSubmitEditing={() => void confirmerLeCode()}
          />
        </View>

        {echec ? (
          <Text accessibilityRole="alert" style={styles.echec}>
            {echec}
          </Text>
        ) : null}

        <GrosBouton
          libelle={enCours ? 'Vérification…' : 'Continuer'}
          onPress={() => void confirmerLeCode()}
          desactive={enCours || code.trim().length === 0}
        />

        {/*
          * L'autre voie est offerte ici, non cachée dans une aide : c'est au moment où le
          * téléphone manque qu'on en a besoin, et c'est précisément le moment où l'on n'a pas la
          * patience de chercher.
          */}
        <GrosBouton
          libelle={
            parCodeDeSecours
              ? "J'ai mon application d'authentification"
              : "Je n'ai pas mon application : utiliser un code de secours"
          }
          variante="efface"
          onPress={() => {
            setParCodeDeSecours((courant) => !courant);
            setCode('');
            setEchec(null);
          }}
        />

        <GrosBouton
          libelle="Recommencer la connexion"
          variante="efface"
          onPress={() => {
            setSecondFacteurAttendu(false);
            setCode('');
            setEchec(null);
          }}
        />
      </ScrollView>
    );
  }

  if (accompagnement) {
    return (
      <ScrollView style={styles.ecran} contentContainerStyle={[styles.contenu, borne]}>
        <Text accessibilityRole="header" style={styles.titre}>
          Qui accompagnez-vous ?
        </Text>

        {accessibles.length === 0 ? (
          <>
            <Text style={styles.precision}>
              Aucune personne ne vous a donné accès à son dossier. C'est elle qui accorde cet accès,
              depuis son propre compte ; personne ne peut le faire à sa place.
            </Text>
            <GrosBouton
              libelle="Revenir au choix du profil"
              variante="efface"
              onPress={() => setAccompagnement(null)}
            />
          </>
        ) : (
          <>
            {accessibles.map((accessible) => (
              <View key={accessible.usager} style={styles.profil}>
                <View style={styles.profilTexte}>
                  <Text style={styles.profilNom}>{accessible.usager}</Text>
                  <Text style={styles.precision}>
                    {accessible.libelleLien}
                    {accessible.peutSaisir ? ' — vous pouvez saisir ses mesures' : ' — consultation seulement'}
                  </Text>
                  {!accessible.suiviOuvert ? (
                    // Un consentement survit à la fin du suivi : le taire ferait attendre des
                    // mesures qui ne seront plus demandées.
                    <Text style={styles.precision}>Son suivi est terminé.</Text>
                  ) : null}
                </View>
                <GrosBouton
                  libelle="Continuer"
                  onPress={() =>
                    onConnexion({
                      racineApi: adresse,
                      identifiantUtilisateur: accompagnement.identifiant,
                      identifiantUsager: accessible.usager,
                      etablissement: accessible.etablissement,
                      roles: accompagnement.roles,
                      nomAffichage: accompagnement.nomAffichage,
                      motDePasseAChanger: accompagnement.motDePasseAChanger,
                    })
                  }
                />
              </View>
            ))}
            <GrosBouton
              libelle="Revenir"
              variante="efface"
              onPress={() => setAccompagnement(null)}
            />
          </>
        )}
      </ScrollView>
    );
  }

  return (
    <ScrollView style={styles.ecran} contentContainerStyle={[styles.contenu, borne]}>
      <Text accessibilityRole="header" style={styles.titre}>
        VINA TÉLÉSOIN
      </Text>
      <Text style={styles.precision}>
        Entrez l'identifiant et le mot de passe que votre équipe de soins vous a remis.
      </Text>
      {revoquee ? (
        <Text style={styles.precision} accessibilityRole="alert">
          Votre accès a été retiré par votre établissement. Ce que cet appareil gardait a été effacé.
        </Text>
      ) : null}
      {effacee ? (
        <Text style={styles.precision} accessibilityRole="alert">
          {libellesDeLaConfigurationGeree.effacee}
        </Text>
      ) : null}
      {refusADire(geree).map((refus) => (
        <Text key={refus} style={styles.echec} accessibilityRole="alert">{refus}</Text>
      ))}

      <View style={styles.champBloc}>
        <Text style={styles.etiquette} nativeID="etiquette-identifiant">
          Votre identifiant
        </Text>
        <TextInput
          accessibilityLabelledBy="etiquette-identifiant"
          accessibilityLabel="Votre identifiant"
          style={styles.champ}
          value={identifiant}
          onChangeText={setIdentifiant}
          autoCapitalize="none"
          autoCorrect={false}
          textContentType="username"
          autoComplete="username"
        />
      </View>

      <View style={styles.champBloc}>
        <Text style={styles.etiquette} nativeID="etiquette-motdepasse">
          Votre mot de passe
        </Text>
        <TextInput
          accessibilityLabelledBy="etiquette-motdepasse"
          accessibilityLabel="Votre mot de passe"
          style={styles.champ}
          value={motDePasse}
          onChangeText={setMotDePasse}
          secureTextEntry
          autoCapitalize="none"
          autoCorrect={false}
          textContentType="password"
          autoComplete="current-password"
          onSubmitEditing={() => void continuer()}
        />
      </View>

      {geree.racineApi !== null ? (
        <Text style={styles.precision}>{libellesDeLaConfigurationGeree.serveurImpose + adresse}</Text>
      ) : (
        <>
          <Pressable
            accessibilityRole="button"
            accessibilityState={{ expanded: adresseVisible }}
            style={styles.repli}
            onPress={() => setAdresseVisible((visible) => !visible)}
          >
            <Text style={styles.replisTexte}>
              {adresseVisible ? '▾' : '▸'} Adresse du serveur
            </Text>
          </Pressable>

          {adresseVisible ? (
            <View style={styles.champBloc}>
              <Text style={styles.etiquette} nativeID="etiquette-adresse">
                Adresse du serveur
              </Text>
              <TextInput
                accessibilityLabelledBy="etiquette-adresse"
                accessibilityLabel="Adresse du serveur"
                style={styles.champ}
                value={racine}
                onChangeText={setRacine}
                autoCapitalize="none"
                autoCorrect={false}
                keyboardType="url"
              />
              <Text style={styles.precision}>
                À modifier seulement si l'équipe technique vous l'a demandé.
              </Text>
            </View>
          ) : null}
        </>
      )}

      {echec ? (
        <Text style={styles.echec} accessibilityRole="alert">
          {echec}
        </Text>
      ) : null}

      <GrosBouton
        libelle="Me connecter"
        enCours={enCours}
        desactive={identifiant.trim().length === 0 || motDePasse.length === 0 || adresse.length === 0}
        onPress={() => void continuer()}
      />
    </ScrollView>
  );
}

const styles = StyleSheet.create({
  ecran: { flex: 1, backgroundColor: theme.fond },
  contenu: { padding: theme.espace4, gap: theme.espace4 },
  titre: { fontSize: theme.tailleTitre, fontWeight: '700', color: theme.texte },
  precision: { fontSize: theme.tailleTexte - 2, color: theme.texteAttenue },
  profil: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: theme.espace3,
    minHeight: theme.cibleMinimale,
    padding: theme.espace4,
    marginBottom: theme.espace3,
    borderWidth: 2,
    // Contour de contrôle : ce bloc est un bouton radio, non une carte.
    borderColor: theme.bordureControle,
    borderRadius: theme.rayon,
    backgroundColor: theme.surface,
  },
  profilChoisi: { borderColor: theme.accent, backgroundColor: '#e8f2f4' },
  profilTexte: { flex: 1, gap: theme.espace1 },
  profilNom: { fontSize: theme.tailleTexte, fontWeight: '700', color: theme.texte },
  marque: { fontSize: 22, color: theme.accent },
  repli: { minHeight: theme.cibleMinimale, justifyContent: 'center' },
  replisTexte: { fontSize: theme.tailleTexte - 2, color: theme.accent, fontWeight: '600' },
  champBloc: { gap: theme.espace2 },
  etiquette: { fontSize: theme.tailleTexte, color: theme.texte, fontWeight: '600' },
  echec: {
    fontSize: theme.tailleTexte - 2,
    color: theme.vigilance,
    backgroundColor: theme.vigilanceFond,
    padding: theme.espace3,
    borderRadius: theme.rayon,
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
});
