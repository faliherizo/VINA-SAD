import { useCallback, useEffect, useState } from 'react';
import { Image, StyleSheet, Text, TextInput, View } from 'react-native';

import { GrosBouton } from '../composants/GrosBouton';
import { libellesDeLAccompagnement } from '../local/accompagnement';
import { libellesDeMesConsentements } from '../local/mes-consentements';
import { ChangerMotDePasse } from './ChangerMotDePasse';
import { ModeDEmploi } from './ModeDEmploi';
import { Ecran } from '../navigation';
import * as SelecteurDImage from 'expo-image-picker';

import {
  adresseDeLaPhoto,
  chargerLaVersion,
  chargerLesProfessions,
  chargerMonCompte,
  chargerMonProfil,
  decrireMonProfil,
  deposerMaPhoto,
  retirerMaPhoto,
  retirerUnAcces,
} from '../services/api';
import {
  AccesAccorde,
  MonCompte as CompteVu,
  Profession,
  Profil,
  VersionDeLaPlateforme,
} from '../services/contrats';
import { Session } from '../services/session';
import { theme } from '../theme';
import { QuestionsDeRecuperation } from './QuestionsDeRecuperation';

/**
 * Espace privé : ce que la plateforme sait de moi, et ce que je peux en défaire.
 *
 * <p>Trois questions, dans cet ordre, parce que c'est celui dans lequel elles se posent : qui
 * suis-je pour la plateforme, qu'ai-je le droit d'y faire, et <strong>qui d'autre voit mes
 * données</strong>. La troisième est la seule qui compte vraiment pour un usager, et c'est celle
 * qu'une application range habituellement le plus loin.
 *
 * <p>Le retrait d'un accès est immédiat et exige un motif : ce motif reste au dossier, et c'est
 * lui qui permet à l'équipe de comprendre — un proche décédé, une brouille, une erreur de saisie —
 * plutôt que de rappeler l'usager pour le lui demander.
 *
 * <p>Les accès déjà retirés restent affichés, marqués comme tels. Les masquer donnerait à croire
 * qu'ils n'ont jamais existé, alors que c'est précisément ce que l'usager vient vérifier quand il
 * doute.
 */

interface Proprietes {
  readonly session: Session;
  readonly onDeconnexion: () => void;
  /** Offert au proche aidant seulement (US-553) : passer à une autre personne accompagnée sans se déconnecter. */
  readonly onChangerDePersonne?: () => void;
  /** Offert à l'usager dans son propre dossier seulement (Devis 16.18) : se prononcer sur l'usage de ses renseignements. */
  readonly onOuvrirMesConsentements?: () => void;
}

export function MonCompte({ session, onDeconnexion, onChangerDePersonne, onOuvrirMesConsentements }: Proprietes) {
  const [compte, setCompte] = useState<CompteVu | null>(null);
  const [profil, setProfil] = useState<Profil | null>(null);
  const [indisponible, setIndisponible] = useState(false);
  const [enRetrait, setEnRetrait] = useState<string | null>(null);
  const [motif, setMotif] = useState('');
  const [enCours, setEnCours] = useState(false);
  const [echecRetrait, setEchecRetrait] = useState(false);
  const [professions, setProfessions] = useState<readonly Profession[]>([]);
  const [enEdition, setEnEdition] = useState(false);
  const [nomSaisi, setNomSaisi] = useState('');
  const [metierChoisi, setMetierChoisi] = useState('');
  const [echecDescription, setEchecDescription] = useState(false);
  const [enChangementDeMotDePasse, setEnChangementDeMotDePasse] = useState(false);
  const [modeDEmploiOuvert, setModeDEmploiOuvert] = useState(false);
  /*
   * Compteur de version de la photo.
   *
   * <p>L'adresse ne change pas quand la photo change : sans lui, la pile réseau réafficherait
   * celle qu'elle a en cache, et la personne conclurait que son geste n'a rien fait — puis
   * recommencerait.
   */
  const [versionPhoto, setVersionPhoto] = useState(0);
  const [enPhoto, setEnPhoto] = useState(false);
  const [version, setVersion] = useState<VersionDeLaPlateforme | null>(null);
  const [echecPhoto, setEchecPhoto] = useState<string | null>(null);

  const rafraichir = useCallback(async () => {
    try {
      const [vu, monProfil] = await Promise.all([chargerMonCompte(), chargerMonProfil()]);
      setCompte(vu);
      setProfil(monProfil);
      setIndisponible(false);
      // La version est accessoire, comme les métiers : son échec n'empêche pas le reste.
      setVersion(await chargerLaVersion().catch(() => null));
      /*
       * La liste des métiers est accessoire : son échec ne doit pas priver l'écran du reste.
       * Sans elle, la description de soi reste fermée plutôt que d'offrir un choix vide.
       */
      try {
        setProfessions(await chargerLesProfessions());
      } catch {
        setProfessions([]);
      }
    } catch {
      setIndisponible(true);
    }
  }, []);

  useEffect(() => {
    void rafraichir();
  }, [rafraichir]);

  const retirer = async (acces: AccesAccorde) => {
    setEnCours(true);
    setEchecRetrait(false);
    try {
      await retirerUnAcces(acces, motif);
      setEnRetrait(null);
      setMotif('');
      await rafraichir();
    } catch {
      // Le formulaire reste ouvert avec son motif : refermer laisserait croire au retrait.
      setEchecRetrait(true);
    } finally {
      setEnCours(false);
    }
  };

  const decrire = async () => {
    setEnCours(true);
    setEchecDescription(false);
    try {
      await decrireMonProfil(nomSaisi.trim(), metierChoisi);
      setEnEdition(false);
      await rafraichir();
    } catch {
      // Le formulaire reste ouvert avec ce qui a été saisi : le refermer ferait croire au succès.
      setEchecDescription(true);
    } finally {
      setEnCours(false);
    }
  };

  const choisirUnePhoto = async () => {
    setEchecPhoto(null);
    /*
     * La permission est demandée au moment du geste, non au démarrage.
     *
     * Une application qui réclame l'accès aux photos avant qu'on lui en ait demandé quoi que ce
     * soit se fait refuser — et la personne ne saura plus comment revenir dessus. Demandée ici,
     * la raison est évidente : elle vient d'appuyer sur « Choisir une photo ».
     */
    const permission = await SelecteurDImage.requestMediaLibraryPermissionsAsync();
    if (!permission.granted) {
      setEchecPhoto(
        "L'accès à vos photos n'a pas été autorisé. Vous pouvez le permettre dans les réglages "
          + 'de votre téléphone.',
      );
      return;
    }

    const choix = await SelecteurDImage.launchImageLibraryAsync({
      // Le tableau, non l'énumération « MediaTypeOptions » : celle-ci est dépréciée depuis le
      // SDK 52 et disparaîtra. Aucune vidéo : un profil porte un visage, pas un film.
      mediaTypes: ['images'],
      // Recadrage carré : la photo s'affiche en rond partout, et laisser recadrer évite qu'un
      // visage se retrouve coupé par un cadrage automatique.
      allowsEditing: true,
      aspect: [1, 1],
      quality: 0.8,
    });
    if (choix.canceled || choix.assets.length === 0) {
      return;
    }

    const image = choix.assets[0];
    if (!image) {
      return;
    }
    setEnPhoto(true);
    try {
      await deposerMaPhoto(
        image.uri,
        image.fileName ?? 'photo.jpg',
        image.mimeType ?? 'image/jpeg',
      );
      setVersionPhoto((version) => version + 1);
      await rafraichir();
    } catch {
      setEchecPhoto("La photo n'a pas été enregistrée. Réessayez lorsque la connexion sera revenue.");
    } finally {
      setEnPhoto(false);
    }
  };

  const retirerLaPhoto = async () => {
    setEnPhoto(true);
    setEchecPhoto(null);
    try {
      await retirerMaPhoto();
      setVersionPhoto((version) => version + 1);
      await rafraichir();
    } catch {
      setEchecPhoto("La photo n'a pas été retirée. Réessayez lorsque la connexion sera revenue.");
    } finally {
      setEnPhoto(false);
    }
  };

  return (
    <Ecran titre="Mon compte">
      <View style={styles.bloc}>
        <Text style={styles.sousTitre} accessibilityRole="header">
          Qui je suis
        </Text>
        {/*
          * Le visage avant le nom, et une initiale quand il n'y en a pas.
          *
          * Ce n'est pas décoratif : un usager âgé qui reçoit un appel de « inf.tremblay » ne sait
          * pas qui l'appelle et laisse sonner. Ce que la personne dépose ici est ce que les autres
          * verront d'elle.
          */}
        <View style={styles.identite}>
          {profil?.avecPhoto ? (
            <Image
              accessibilityIgnoresInvertColors
              accessibilityLabel={`Photo de ${profil.nomAffichage}`}
              style={styles.photo}
              source={{ uri: adresseDeLaPhoto(profil.identifiant, versionPhoto) }}
            />
          ) : (
            <View style={styles.photoAbsente}>
              <Text style={styles.initiale} accessibilityElementsHidden>
                {(profil?.nomAffichage ?? session.nomAffichage).trim().charAt(0).toUpperCase()}
              </Text>
            </View>
          )}
          <Text style={styles.valeur}>{profil?.nomAffichage ?? session.nomAffichage}</Text>
        </View>

        <GrosBouton
          libelle={profil?.avecPhoto ? 'Changer ma photo' : 'Ajouter ma photo'}
          variante="efface"
          enCours={enPhoto}
          onPress={() => void choisirUnePhoto()}
        />
        {profil?.avecPhoto ? (
          <GrosBouton
            libelle="Retirer ma photo"
            variante="efface"
            enCours={enPhoto}
            onPress={() => void retirerLaPhoto()}
          />
        ) : null}
        {echecPhoto ? (
          <Text style={styles.echec} accessibilityRole="alert">
            {echecPhoto}
          </Text>
        ) : null}
        {profil?.libelleProfession ? (
          <Text style={styles.precision}>{profil.libelleProfession}</Text>
        ) : null}
        <Text style={styles.precision}>
          Établissement : {compte?.etablissement ?? session.etablissement}
        </Text>
        <Text style={styles.precision}>Identifiant : {compte?.identifiant ?? session.identifiantUtilisateur}</Text>
        {session.identifiantUsager !== session.identifiantUtilisateur ? (
          <Text style={styles.precision}>
            Vous accompagnez une personne suivie ; ce que vous consultez et saisissez est enregistré
            à votre nom, non au sien.
          </Text>
        ) : null}
        {onChangerDePersonne ? (
          <GrosBouton libelle={libellesDeLAccompagnement.changer} variante="efface" onPress={onChangerDePersonne} />
        ) : null}

        {/*
          * Se décrire est un geste de l'usager lui-même, jamais une source de droit.
          *
          * Le profil ne décide de rien — il se modifie soi-même, et une donnée qu'on se donne ne
          * peut pas gouverner ses accès. Il rend seulement reconnaissable une personne déjà
          * autorisée : quelqu'un qui reçoit un appel de « proche.demonstration » ne sait pas qui
          * l'appelle, et laisse sonner.
          */}
        {enEdition ? (
          <View style={styles.formulaire}>
            <Text style={styles.etiquette} nativeID="etiquette-nom">
              Le nom que votre équipe verra
            </Text>
            <TextInput
              accessibilityLabelledBy="etiquette-nom"
              accessibilityLabel="Le nom que votre équipe verra"
              style={styles.champ}
              value={nomSaisi}
              onChangeText={setNomSaisi}
            />

            {professions.length > 0 ? (
              <>
                <Text style={styles.etiquette}>Votre métier, s'il y a lieu</Text>
                {professions.map((metier) => (
                  <GrosBouton
                    key={metier.id}
                    libelle={metier.libelle}
                    variante={metierChoisi === metier.id ? 'principal' : 'efface'}
                    onPress={() => setMetierChoisi(metier.id)}
                  />
                ))}
              </>
            ) : null}

            {echecDescription ? (
              <Text style={styles.echec}>
                La modification n'a pas abouti. Votre profil est inchangé ; réessayez lorsque la
                connexion sera revenue.
              </Text>
            ) : null}

            <GrosBouton
              libelle="Enregistrer"
              enCours={enCours}
              onPress={() => void decrire()}
            />
            <GrosBouton
              libelle="Annuler"
              variante="efface"
              onPress={() => {
                setEnEdition(false);
                setEchecDescription(false);
              }}
            />
          </View>
        ) : (
          <GrosBouton
            libelle="Modifier mon nom et mon métier"
            variante="efface"
            onPress={() => {
              setNomSaisi(profil?.nomAffichage ?? session.nomAffichage);
              setMetierChoisi(profil?.profession ?? professions[0]?.id ?? '');
              setEchecDescription(false);
              setEnEdition(true);
            }}
          />
        )}
      </View>

      <View style={styles.bloc}>
        <Text style={styles.sousTitre} accessibilityRole="header">
          Ce que je peux faire
        </Text>
        {indisponible ? (
          <Text style={styles.precision}>
            Ces informations viennent du serveur et ne sont pas disponibles hors connexion.
          </Text>
        ) : compte && compte.roles.length > 0 ? (
          compte.roles.map((role) => (
            <View key={role.code} style={styles.ligne}>
              <Text style={styles.valeurPetite}>{role.libelle}</Text>
              {/* La portée en clair : « ROLE_TS_USAGER » ne dit rien à la personne concernée. */}
              <Text style={styles.precision}>{role.portee}</Text>
            </View>
          ))
        ) : (
          <Text style={styles.precision}>Aucun droit particulier.</Text>
        )}
      </View>

      {compte?.estUnProfessionnel && compte.equipes.length > 0 ? (
        <View style={styles.bloc}>
          <Text style={styles.sousTitre} accessibilityRole="header">
            Mes équipes
          </Text>
          {compte.equipes.map((equipe) => (
            <View key={equipe.identifiant} style={styles.ligne}>
              <Text style={styles.valeurPetite}>{equipe.libelle}</Text>
              <Text style={styles.precision}>{equipe.pointDeService}</Text>
            </View>
          ))}
        </View>
      ) : null}

      {compte?.estUnUsager ? (
        <View style={styles.bloc}>
          <Text style={styles.sousTitre} accessibilityRole="header">
            Qui a accès à mes données
          </Text>

          {compte.accesAccordes.length === 0 ? (
            <Text style={styles.precision}>
              Vous n'avez donné accès à personne. Seule votre équipe de soins voit vos mesures.
            </Text>
          ) : (
            compte.accesAccordes.map((acces) => (
              <View key={acces.identifiant} style={[styles.acces, !acces.actif && styles.accesRetire]}>
                <Text style={styles.valeurPetite}>{acces.beneficiaire}</Text>
                <Text style={styles.precision}>{acces.libelleType}</Text>
                <Text style={styles.precision}>{decrirePermissions(acces)}</Text>
                <Text style={styles.precision}>
                  Accordé le {new Date(acces.accordeA).toLocaleDateString('fr-CA')}
                </Text>

                {acces.actif ? (
                  enRetrait === acces.identifiant ? (
                    <View style={styles.formulaire}>
                      <Text style={styles.etiquette}>Pourquoi retirez-vous cet accès ?</Text>
                      <TextInput
                        accessibilityLabel="Motif du retrait"
                        style={styles.champ}
                        value={motif}
                        onChangeText={setMotif}
                        multiline
                      />
                      {echecRetrait ? (
                        <Text style={styles.echec}>
                          Le retrait n'a pas abouti. L'accès est toujours en place ; réessayez
                          lorsque la connexion sera revenue.
                        </Text>
                      ) : null}
                      <GrosBouton
                        libelle="Retirer l'accès"
                        enCours={enCours}
                        onPress={() => void retirer(acces)}
                      />
                      <GrosBouton
                        libelle="Annuler"
                        variante="efface"
                        onPress={() => {
                          setEnRetrait(null);
                          setEchecRetrait(false);
                        }}
                      />
                    </View>
                  ) : (
                    <GrosBouton
                      libelle="Retirer cet accès"
                      variante="efface"
                      onPress={() => {
                        setEnRetrait(acces.identifiant);
                        setMotif('');
                        setEchecRetrait(false);
                      }}
                    />
                  )
                ) : (
                  <Text style={styles.retire}>
                    Accès retiré
                    {acces.revoqueA
                      ? ` le ${new Date(acces.revoqueA).toLocaleDateString('fr-CA')}`
                      : ''}
                  </Text>
                )}
              </View>
            ))
          )}
        </View>
      ) : null}

      {/*
        * Placé avant « Fermer la session », et non après.
        *
        * C'est le dernier bloc que l'on lit quand on descend jusqu'au bouton de déconnexion ;
        * après lui, personne ne le verrait. Or c'est précisément le réglage qu'on ne fait qu'une
        * fois, et qu'on ne fait pas si on ne tombe pas dessus.
        */}
      <View style={styles.bloc}>
        <Text style={styles.sousTitre} accessibilityRole="header">
          Si j'oublie mon mot de passe
        </Text>
        <QuestionsDeRecuperation />
      </View>

      {/*
        * FONC-S12 — la version en service, pour qu'un usager puisse la dire à qui l'aide au
        * téléphone. Le commit inconnu est écrit tel quel, jamais deviné.
        */}
      <View style={styles.bloc}>
        <Text style={styles.sousTitre} accessibilityRole="header">
          Version de la plateforme
        </Text>
        {version ? (
          <>
            <Text style={styles.valeurPetite}>Version {version.numero}</Text>
            <Text style={styles.precision}>
              {version.commit ? `Commit ${version.commit}` : 'Commit inconnu : construite hors du dépôt git'}
            </Text>
            {version.construiteLe ? (
              <Text style={styles.precision}>
                Construite le {new Date(version.construiteLe).toLocaleDateString('fr-CA')}
              </Text>
            ) : null}
          </>
        ) : (
          <Text style={styles.precision}>
            La version vient du serveur et n'est pas disponible hors connexion.
          </Text>
        )}
      </View>

      {onOuvrirMesConsentements ? (
        <View style={styles.bloc}>
          <Text style={styles.sousTitre} accessibilityRole="header">
            {libellesDeMesConsentements.titre}
          </Text>
          <GrosBouton libelle={libellesDeMesConsentements.ouvrir} variante="efface" onPress={onOuvrirMesConsentements} />
        </View>
      ) : null}

      {/*
        * Le mode d'emploi (FONC-S10) : ici, parce que cet onglet est le seul toujours présent, et
        * que la barre ne peut pas recevoir un septième onglet.
        */}
      <View style={styles.bloc}>
        <Text style={styles.sousTitre} accessibilityRole="header">
          Mode d'emploi
        </Text>
        {modeDEmploiOuvert ? (
          <ModeDEmploi onFermer={() => setModeDEmploiOuvert(false)} />
        ) : (
          <GrosBouton
            libelle="Lire le mode d'emploi"
            variante="efface"
            onPress={() => setModeDEmploiOuvert(true)}
          />
        )}
      </View>

      <View style={styles.bloc}>
        <Text style={styles.sousTitre} accessibilityRole="header">
          Fermer la session
        </Text>
        <Text style={styles.precision}>
          Les mesures que vous avez prises sans réseau restent conservées sur l'appareil et partiront
          à votre prochaine ouverture.
        </Text>
        {/*
          * Changer son mot de passe quand on le décide, non seulement quand on y est forcé.
          *
          * L'écran bloquant ne paraît qu'après une ouverture de compte ou une réinitialisation.
          * Quelqu'un qui soupçonne que son mot de passe a été vu n'a aucune raison d'attendre
          * qu'on le lui réinitialise pour en changer — et devoir appeler l'établissement pour cela
          * transforme un réflexe de prudence en démarche.
          */}
        {enChangementDeMotDePasse ? (
          <ChangerMotDePasse
            nomAffichage={profil?.nomAffichage ?? session.nomAffichage}
            onChange={() => setEnChangementDeMotDePasse(false)}
          />
        ) : (
          <GrosBouton
            libelle="Changer mon mot de passe"
            variante="efface"
            onPress={() => setEnChangementDeMotDePasse(true)}
          />
        )}

        <GrosBouton libelle="Me déconnecter" variante="efface" onPress={onDeconnexion} />
      </View>
    </Ecran>
  );
}

function decrirePermissions(acces: AccesAccorde): string {
  const permissions: string[] = [];
  if (acces.consultation) {
    permissions.push('voit vos mesures');
  }
  if (acces.saisie) {
    permissions.push('peut en saisir pour vous');
  }
  if (acces.notifications) {
    permissions.push('reçoit vos alertes');
  }
  return permissions.length > 0 ? permissions.join(', ') : 'aucun droit';
}

const styles = StyleSheet.create({
  bloc: {
    backgroundColor: theme.surface,
    borderRadius: theme.rayon,
    borderWidth: 1,
    borderColor: theme.bordure,
    padding: theme.espace4,
    gap: theme.espace2,
  },
  sousTitre: { fontSize: theme.tailleTexte + 2, fontWeight: '700', color: theme.texte },
  identite: { flexDirection: 'row', alignItems: 'center', gap: theme.espace4 },
  photo: { width: 72, height: 72, borderRadius: 36, backgroundColor: theme.surfaceAttenuee },
  photoAbsente: {
    width: 72,
    height: 72,
    borderRadius: 36,
    backgroundColor: theme.surfaceAttenuee,
    alignItems: 'center',
    justifyContent: 'center',
  },
  initiale: { fontSize: theme.tailleTitre, fontWeight: '700', color: theme.texteAttenue },
  valeur: { fontSize: theme.tailleValeur - 8, fontWeight: '700', color: theme.texte },
  valeurPetite: { fontSize: theme.tailleTexte, fontWeight: '600', color: theme.texte },
  precision: { fontSize: theme.tailleTexte - 2, color: theme.texteAttenue },
  ligne: { gap: theme.espace1, paddingVertical: theme.espace2 },
  acces: {
    gap: theme.espace2,
    paddingVertical: theme.espace3,
    borderTopWidth: 1,
    borderTopColor: theme.bordure,
  },
  // Un accès retiré se distingue par un fond et un liseré, jamais par une opacité : l'affaiblir
  // ferait tomber le contraste du texte sous le seuil lisible.
  accesRetire: {
    backgroundColor: theme.fond,
    borderLeftWidth: 4,
    borderLeftColor: theme.texteDiscret,
    paddingLeft: theme.espace3,
  },
  retire: { fontSize: theme.tailleTexte - 2, color: theme.texte, fontWeight: '700' },
  formulaire: { gap: theme.espace2 },
  etiquette: { fontSize: theme.tailleTexte, color: theme.texte, fontWeight: '600' },
  champ: {
    minHeight: 88,
    borderWidth: 2,
    borderColor: theme.bordureControle,
    borderRadius: theme.rayon,
    padding: theme.espace3,
    fontSize: theme.tailleTexte,
    color: theme.texte,
    backgroundColor: theme.surface,
    textAlignVertical: 'top',
  },
  echec: {
    fontSize: theme.tailleTexte - 2,
    color: theme.vigilance,
    backgroundColor: theme.vigilanceFond,
    padding: theme.espace3,
    borderRadius: theme.rayon,
  },
});
