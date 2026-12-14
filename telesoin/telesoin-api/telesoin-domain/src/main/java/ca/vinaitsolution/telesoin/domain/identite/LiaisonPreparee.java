package ca.vinaitsolution.telesoin.domain.identite;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Une liaison institutionnelle préparée par l'administration de l'établissement, pour un compte existant, en attente de
 * la première connexion de la personne (critères 18.1, 18.8, 18.12; ADR-0261, qui complète ADR-0249).
 *
 * <p>Une personne qui travaille dans deux établissements du même locataire a deux comptes Télésoin, d'identifiants
 * distincts, puisque l'identifiant de connexion est unique sur la plateforme. La revendication de rattachement (l'UPN)
 * ne désigne que l'un d'eux; pour l'autre, l'administration dit d'avance quelle identité fédérée l'ouvrira. À la
 * première connexion qui l'atteste, la liaison préparée devient la liaison réelle, et se clôt.
 *
 * <p>Elle ne vit qu'un temps ({@code expireLe}) : une identité saisie et jamais utilisée ne reste pas ouverte. Elle ne
 * s'efface pas : close, elle garde qui l'a préparée, et comment elle a cessé d'attendre.
 *
 * @param cloture comment et quand elle a cessé d'attendre; {@code null} tant qu'elle est ouverte
 */
public record LiaisonPreparee(UUID identifiant, IdentifiantEtablissement etablissement, String compte,
                              AttenteDeLiaison attente, SignatureDeVersion preparee, Instant expireLe,
                              Cloture cloture) {

    /** La fin d'une liaison préparée : son issue, signée. */
    public record Cloture(IssueDeLiaisonPreparee issue, SignatureDeVersion signature) {

        public Cloture {
            if (issue == null || signature == null) {
                throw new LiaisonPrepareeImpossible("refus.domaine.identite.cloture-liaison-preparee-signee",
                        "La clôture d'une liaison préparée dit son issue, par qui et quand.");
            }
        }
    }

    public LiaisonPreparee {
        if (identifiant == null || etablissement == null || compte == null || compte.isBlank() || attente == null
                || preparee == null || expireLe == null || !expireLe.isAfter(preparee.le())) {
            throw new LiaisonPrepareeImpossible("refus.domaine.identite.liaison-preparee-complete",
                    "Une liaison préparée nomme son établissement, le compte, l'identité attendue, qui l'a préparée et "
                    + "une échéance postérieure à sa préparation.");
        }
    }

    /** Une liaison neuve, ouverte jusqu'à l'échéance que fixe la validité de l'établissement. */
    public static LiaisonPreparee preparer(UUID identifiant, String compte, AttenteDeLiaison attente,
                                           Preparation preparation) {
        return new LiaisonPreparee(identifiant, preparation.etablissement(), compte, attente, preparation.signature(),
                preparation.signature().le().plus(preparation.validite()), null);
    }

    /** Qui prépare, pour quel établissement, et pour combien de temps. */
    public record Preparation(IdentifiantEtablissement etablissement, SignatureDeVersion signature, Duration validite) {
    }

    /** Ni close, ni échue. */
    public boolean estEnAttenteA(Instant maintenant) {
        return cloture == null && maintenant.isBefore(expireLe);
    }

    /** Close, ou ouverte encore? Une liaison échue mais non close reste ouverte jusqu'à ce qu'on la remplace. */
    public boolean estOuverte() {
        return cloture == null;
    }

    public Optional<Cloture> close() {
        return Optional.ofNullable(cloture);
    }

    /** Cette identité attestée ouvre-t-elle cette liaison, à cet instant? */
    public boolean estAttesteePar(IdentiteAttestee identite, Instant maintenant) {
        return estEnAttenteA(maintenant) && attente.estAttesteePar(identite.sujet(), identite.attributs());
    }

    /** La personne s'est connectée : la liaison réelle est inscrite, signée du compte lui-même. */
    public LiaisonPreparee consommer(Instant maintenant) {
        exigerEnAttente(maintenant);
        return clore(IssueDeLiaisonPreparee.CONSOMMEE, new SignatureDeVersion(compte, maintenant));
    }

    /** L'administration la retire avant toute connexion. */
    public LiaisonPreparee revoquer(SignatureDeVersion signature) {
        exigerEnAttente(signature.le());
        return clore(IssueDeLiaisonPreparee.REVOQUEE, signature);
    }

    /** Échue sans connexion, elle est close au moment où une autre la remplace. */
    public LiaisonPreparee constaterLEcheance(SignatureDeVersion signature) {
        if (!estOuverte() || estEnAttenteA(signature.le())) {
            throw new LiaisonPrepareeImpossible("refus.domaine.identite.liaison-preparee-non-echue",
                    "Seule une liaison préparée ouverte et échue se clôt comme échue.");
        }
        return clore(IssueDeLiaisonPreparee.ECHUE, signature);
    }

    private void exigerEnAttente(Instant maintenant) {
        if (!estEnAttenteA(maintenant)) {
            throw new LiaisonPrepareeImpossible("refus.domaine.identite.liaison-preparee-plus-en-attente",
                    "Cette liaison préparée n'attend plus : elle a été utilisée, révoquée, ou elle est échue.");
        }
    }

    private LiaisonPreparee clore(IssueDeLiaisonPreparee issue, SignatureDeVersion signature) {
        return new LiaisonPreparee(identifiant, etablissement, compte, attente, preparee, expireLe,
                new Cloture(issue, signature));
    }
}
