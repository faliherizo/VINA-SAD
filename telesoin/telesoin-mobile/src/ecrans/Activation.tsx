import { useEffect, useState } from 'react';
import { Linking, ScrollView, StyleSheet, Text, TextInput, View } from 'react-native';

import { GrosBouton } from '../composants/GrosBouton';
import {
  OffreDIdentiteNumerique,
  adresseDActivationWeb,
  criteresDuMotDePasse,
  demandeDActivation,
} from '../local/activation';
import { useContenuBorne } from '../navigation';
import { CompteActive, activerLeCompte, lireLesOffresDIdentiteNumerique } from '../services/api';
import { theme } from '../theme';

/**
 * Activation du compte du portail, ouverte par le lien reçu (US-643, ADR-0244).
 *
 * <p>Version minimale de l'écran web : code de remise, date de naissance de la personne suivie, mot de passe choisi
 * et sa confirmation, puis l'identifiant attribué et le retour à la connexion. Le second facteur, imposé ou proposé,
 * s'active à la connexion ou dans « Mon compte » : le jeton n'est jamais écrit sur l'appareil, et l'écran l'oublie
 * dès qu'on le quitte.
 *
 * <p>Si un établissement l'offre, l'activation avec l'identité numérique gouvernementale (US-649, ADR-0264) ouvre le
 * même lien dans le navigateur de l'appareil : le retour du fournisseur d'identité est une adresse web exacte.
 */

interface Proprietes {
  readonly jeton: string;
  readonly racine: string;
  readonly onTermine: () => void;
}

export function Activation({ jeton, racine, onTermine }: Proprietes) {
  const borne = useContenuBorne();
  const [code, setCode] = useState('');
  const [dateDeNaissance, setDateDeNaissance] = useState('');
  const [motDePasse, setMotDePasse] = useState('');
  const [confirmation, setConfirmation] = useState('');
  const [enCours, setEnCours] = useState(false);
  const [echec, setEchec] = useState<string | null>(null);
  const [compte, setCompte] = useState<CompteActive | null>(null);
  const [offres, setOffres] = useState<readonly OffreDIdentiteNumerique[]>([]);

  useEffect(() => {
    let actif = true;
    void lireLesOffresDIdentiteNumerique(racine).then((lues) => { if (actif) setOffres(lues); });
    return () => { actif = false; };
  }, [racine]);

  const adresseWeb = offres.length > 0 ? adresseDActivationWeb(racine, jeton) : null;

  const demande = demandeDActivation(jeton, { code, dateDeNaissance, motDePasse, confirmation });

  const activer = async () => {
    if (!demande) return;
    setEnCours(true);
    setEchec(null);
    try {
      setCompte(await activerLeCompte(racine, demande));
      setMotDePasse('');
      setConfirmation('');
    } catch (erreur) {
      setEchec((erreur as Error).message);
    } finally {
      setEnCours(false);
    }
  };

  if (compte) {
    return (
      <ScrollView style={styles.ecran} contentContainerStyle={[styles.contenu, borne]} keyboardShouldPersistTaps="handled">
        <Text accessibilityRole="header" style={styles.titre}>Votre compte est ouvert</Text>
        <Text style={styles.etiquette}>Votre identifiant de connexion :</Text>
        <Text style={styles.identifiant} selectable>{compte.identifiant}</Text>
        <Text style={styles.precision}>
          Notez-le : c'est lui, avec votre mot de passe, qui vous connecte. Il ne vous nomme pas, pour protéger votre
          vie privée.
        </Text>
        <Text style={styles.precision}>
          {compte.secondFacteur === 'IMPOSE'
            ? 'Votre établissement exige un second facteur : il vous sera demandé à la connexion.'
            : 'Recommandé : activez un second facteur dans « Mon compte », après la connexion.'}
        </Text>
        <GrosBouton libelle="Aller à la connexion" onPress={onTermine} />
      </ScrollView>
    );
  }

  return (
    <ScrollView style={styles.ecran} contentContainerStyle={[styles.contenu, borne]} keyboardShouldPersistTaps="handled">
      <Text accessibilityRole="header" style={styles.titre}>Activer votre compte</Text>
      <Text style={styles.precision}>
        Saisissez le code de remise que votre équipe de soins vous a donné et la date de naissance de la personne
        suivie, puis choisissez votre mot de passe.
      </Text>

      <Champ etiquette="Code de remise" valeur={code} onChange={setCode} majuscules />
      <Champ etiquette="Date de naissance de la personne suivie (AAAA-MM-JJ)" valeur={dateDeNaissance}
             onChange={setDateDeNaissance} />
      <Champ etiquette="Mot de passe choisi" valeur={motDePasse} onChange={setMotDePasse} secret />
      <Champ etiquette="Confirmez le mot de passe" valeur={confirmation} onChange={setConfirmation} secret />

      <View accessibilityLabel="Votre mot de passe" style={styles.champBloc}>
        {criteresDuMotDePasse(motDePasse, confirmation).map((critere) => (
          <Text key={critere.texte} style={critere.fait ? styles.fait : styles.precision}>
            {critere.fait ? 'Fait : ' : 'À faire : '}{critere.texte}
          </Text>
        ))}
      </View>

      {echec ? <Text style={styles.echec} accessibilityRole="alert">{echec}</Text> : null}

      <GrosBouton libelle="Activer mon compte" enCours={enCours} desactive={!demande} onPress={() => void activer()} />

      {adresseWeb ? (
        <View style={styles.champBloc}>
          <Text accessibilityRole="header" style={styles.etiquette}>Ou avec votre identité numérique</Text>
          <Text style={styles.precision}>
            Sans choisir de mot de passe : la page d'activation s'ouvre dans votre navigateur. Vous y saisissez le
            même code de remise et la même date de naissance, puis vous vous identifiez auprès du service d'identité
            numérique.
          </Text>
          <GrosBouton libelle="Activer avec l'identité numérique" variante="efface"
                      onPress={() => void Linking.openURL(adresseWeb)} />
        </View>
      ) : null}
      <GrosBouton libelle="Retour à la connexion" variante="efface" onPress={onTermine} />
    </ScrollView>
  );
}

function Champ({ etiquette, valeur, onChange, secret = false, majuscules = false }: {
  etiquette: string; valeur: string; onChange: (valeur: string) => void; secret?: boolean; majuscules?: boolean;
}) {
  return (
    <View style={styles.champBloc}>
      <Text style={styles.etiquette}>{etiquette}</Text>
      <TextInput
        accessibilityLabel={etiquette}
        style={styles.champ}
        value={valeur}
        onChangeText={onChange}
        secureTextEntry={secret}
        autoCapitalize={majuscules ? 'characters' : 'none'}
        autoCorrect={false}
        textContentType={secret ? 'newPassword' : 'none'}
      />
    </View>
  );
}

const styles = StyleSheet.create({
  ecran: { flex: 1, backgroundColor: theme.fond },
  contenu: { padding: theme.espace4, gap: theme.espace4 },
  titre: { fontSize: theme.tailleTitre, fontWeight: '700', color: theme.texte },
  precision: { fontSize: theme.tailleTexte - 2, color: theme.texteAttenue },
  fait: { fontSize: theme.tailleTexte - 2, color: theme.texte, fontWeight: '700' },
  champBloc: { gap: theme.espace2 },
  etiquette: { fontSize: theme.tailleTexte, fontWeight: '700', color: theme.texte },
  identifiant: { fontSize: theme.tailleTitre, fontWeight: '700', color: theme.texte, letterSpacing: 1 },
  champ: {
    borderWidth: 1,
    borderColor: theme.bordureControle,
    borderRadius: theme.rayon,
    padding: theme.espace4,
    fontSize: theme.tailleValeur,
    color: theme.texte,
    backgroundColor: theme.surface,
  },
  echec: { fontSize: theme.tailleTexte, color: theme.urgente },
});
