package ca.vinaitsolution.telesoin.domain.consentement;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Une ligne de l'historique du consentement d'un usager à une finalité : un accord, un refus ou une
 * révocation, avec sa preuve (critère 16.18 du Devis, ADR-0028).
 *
 * <p>Immuable et conservée : une révocation ne modifie pas l'accord qu'elle retire, elle s'ajoute
 * après lui. Il reste ainsi possible d'établir, des années plus tard, ce que l'usager avait accepté,
 * sur quel texte, devant qui et par quel moyen.
 *
 * @param rang rang de la ligne dans l'historique de l'usager pour cette finalité, à partir de 1
 */
public record DeclarationDeConsentement(UUID identifiant, IdentifiantEtablissement etablissement,
                                        IdentifiantUsager usager, IdentifiantValeur finalite, int rang,
                                        Nature nature, Preuve preuve) {

    static final int LONGUEUR_DE_L_AUTEUR = 128;
    static final int LONGUEUR_DE_LA_VERSION = 64;
    static final int LONGUEUR_DU_MOTIF = 512;

    /** Les trois actes que le code distingue pour établir l'état du consentement. */
    public enum Nature {
        ACCORD,
        REFUS,
        REVOCATION
    }

    /**
     * La preuve d'une déclaration : quand, recueillie par qui, par quel moyen (valeur du référentiel
     * {@link FinaliteDeConsentement#REFERENTIEL_DU_MOYEN}), sur quelle version du texte présenté à
     * l'usager, et pour quel motif s'il en a donné un.
     *
     * <p>La version du texte est exigée de l'accord et du refus : c'est sur un texte que l'usager se
     * prononce. Une révocation n'en exige pas — l'usager retire ce qu'il avait accepté, sans avoir à
     * relire quoi que ce soit —, et le motif reste facultatif : retirer son consentement ne se justifie
     * pas.
     */
    public record Preuve(Instant survenueA, String recueilliPar, IdentifiantValeur moyen,
                         String versionDuTexte, String motif) {

        public Preuve {
            if (survenueA == null) {
                throw new RegleMetierViolee("refus.domaine.consentement.instant-declaration-consentement-obligatoire",
                        "L'instant d'une déclaration de consentement est obligatoire.");
            }
            recueilliPar = exigerTexte(recueilliPar, LONGUEUR_DE_L_AUTEUR,
                    "La personne qui a recueilli la déclaration doit être identifiée",
                    () -> new RegleMetierViolee("refus.domaine.consentement.personne-ayant-recueilli-declaration-identifiee",
                            "La personne qui a recueilli la déclaration doit être identifiée."));
            if (moyen == null) {
                throw new RegleMetierViolee("refus.domaine.consentement.moyen-lequel-declaration-ete-recueillie",
                        "Le moyen par lequel la déclaration a été recueillie est obligatoire.");
            }
            versionDuTexte = facultatif(versionDuTexte, LONGUEUR_DE_LA_VERSION, "La version du texte présenté");
            motif = facultatif(motif, LONGUEUR_DU_MOTIF, "Le motif");
        }

        public Optional<String> versionDuTexteEventuelle() {
            return Optional.ofNullable(versionDuTexte);
        }

        public Optional<String> motifEventuel() {
            return Optional.ofNullable(motif);
        }
    }

    public DeclarationDeConsentement {
        if (identifiant == null || etablissement == null || usager == null || finalite == null) {
            throw new RegleMetierViolee(
                    "refus.domaine.consentement.declaration-consentement-porte-son-identifiant", "Une déclaration de consentement porte son identifiant, son établissement, son usager et sa finalité.");
        }
        if (rang < 1) {
            throw new RegleMetierViolee("refus.domaine.consentement.rang-declaration-consentement-commence-1",
                    "Le rang d'une déclaration de consentement commence à 1.");
        }
        if (nature == null || preuve == null) {
            throw new RegleMetierViolee("refus.domaine.consentement.declaration-consentement-porte-sa-nature-sa",
                    "Une déclaration de consentement porte sa nature et sa preuve.");
        }
        if (nature != Nature.REVOCATION && preuve.versionDuTexte() == null) {
            throw new RegleMetierViolee("refus.domaine.consentement.version-texte-presente-usager-obligatoire-accord",
                    "La version du texte présenté à l'usager est obligatoire pour un accord "
                    + "ou un refus : c'est sur ce texte qu'il s'est prononcé.");
        }
    }

    /** L'état auquel cette déclaration amène le consentement. */
    public EtatDuConsentement etatApres() {
        return switch (nature) {
            case ACCORD -> EtatDuConsentement.ACCORDE;
            case REFUS -> EtatDuConsentement.REFUSE;
            case REVOCATION -> EtatDuConsentement.REVOQUE;
        };
    }

    private static String exigerTexte(String texte, int longueur, String sujet,
                                      Supplier<RegleMetierViolee> manquant) {
        String nettoye = facultatif(texte, longueur, sujet);
        if (nettoye == null) {
            throw manquant.get();
        }
        return nettoye;
    }

    private static String facultatif(String texte, int longueur, String sujet) {
        if (texte == null || texte.isBlank()) {
            return null;
        }
        String nettoye = texte.strip();
        if (nettoye.length() > longueur) {
            throw new RegleMetierViolee("refus.domaine.consentement.depasse-caracteres",
                    "{{sujet}} ne dépasse pas {{longueur}} caractères.",
                    ParametreDeRefus.texte("sujet", String.valueOf(sujet)),
                    ParametreDeRefus.texte("longueur", String.valueOf(longueur)));
        }
        return nettoye;
    }
}
