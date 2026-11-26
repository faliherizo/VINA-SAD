package ca.vinaitsolution.telesoin.domain.identite;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.regex.Pattern;

/**
 * Aller-retour en cours chez le fournisseur d'identités (devis 18.12; ADR-0025).
 *
 * <p>Trois valeurs imprévisibles, chacune contre une attaque distincte :
 *
 * <ul>
 *   <li>l'<strong>état</strong> lie le retour à cette demande — sans lui, un tiers ferait aboutir
 *       chez nous une autorisation obtenue ailleurs (falsification de requête);</li>
 *   <li>le <strong>nonce</strong> est recopié par le fournisseur dans le jeton signé — un jeton
 *       capturé et rejoué ne porte pas celui de cette demande;</li>
 *   <li>le <strong>vérificateur PKCE</strong> n'est révélé qu'à l'échange du code — un code
 *       intercepté dans la redirection ne s'échange pas sans lui.</li>
 * </ul>
 *
 * <p>La demande est conservée côté serveur, dans la session, et ne vit que dix minutes : au-delà,
 * personne n'est plus devant l'écran du fournisseur.
 *
 * @param compteAttendu pour une réauthentification, le compte de la session en cours; le retour
 *                      doit l'attester lui, et nul autre
 */
public record DemandeDeFederation(IdentifiantEtablissement etablissement, String etat, String nonce,
                                  String verificateur, Invite invite, Instant creeeA, String compteAttendu) {

    public static final Duration VALIDITE = Duration.ofMinutes(10);

    /** RFC 7636 : 43 à 128 caractères non réservés. */
    private static final Pattern VERIFICATEUR = Pattern.compile("[A-Za-z0-9._~-]{43,128}");

    /** Ce que l'on demande au fournisseur, en plus d'authentifier. */
    public enum Invite {
        /** Connexion ordinaire : le fournisseur réutilise sa propre session s'il en a une. */
        CONNEXION,
        /** Preuve d'identité fraîche, exigée avant une action sensible. */
        REAUTHENTIFICATION
    }

    public DemandeDeFederation {
        if (etablissement == null || invite == null || creeeA == null) {
            throw new RegleMetierViolee("refus.domaine.identite.demande-federation-nomme-son-etablissement-son",
                    "Une demande de fédération nomme son établissement et son instant.");
        }
        if (etat == null || etat.length() < 32 || nonce == null || nonce.length() < 32) {
            throw new RegleMetierViolee("refus.domaine.identite.etat-nonce-valeurs-imprevisibles-moins-32",
                    "L'état et le nonce sont des valeurs imprévisibles d'au moins 32 caractères.");
        }
        if (verificateur == null || !VERIFICATEUR.matcher(verificateur).matches()) {
            throw new RegleMetierViolee("refus.domaine.identite.verificateur-pkce-compte-43-128-caracteres-non",
                    "Le vérificateur PKCE compte de 43 à 128 caractères non réservés.");
        }
        if ((invite == Invite.CONNEXION) != (compteAttendu == null)) {
            throw new RegleMetierViolee("refus.domaine.identite.seule-reauthentification-attend-compte",
                    "Seule la réauthentification attend un compte.");
        }
    }

    public boolean estValableA(Instant maintenant) {
        return !maintenant.isBefore(creeeA) && maintenant.isBefore(creeeA.plus(VALIDITE));
    }

    /** Comparaison en temps constant : la durée d'une comparaison naïve trahit le préfixe commun. */
    public boolean concordeAvec(String etatRecu) {
        return etatRecu != null && MessageDigest.isEqual(etat.getBytes(StandardCharsets.UTF_8),
                etatRecu.getBytes(StandardCharsets.UTF_8));
    }
}
