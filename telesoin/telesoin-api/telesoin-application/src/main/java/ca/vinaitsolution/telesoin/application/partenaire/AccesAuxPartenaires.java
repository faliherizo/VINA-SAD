package ca.vinaitsolution.telesoin.application.partenaire;

import ca.vinaitsolution.telesoin.application.organisation.PorteeDesEquipes;
import ca.vinaitsolution.telesoin.domain.consentement.TraitementSoumisAuConsentement;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.partenaire.FonctionDuPortail;
import ca.vinaitsolution.telesoin.domain.partenaire.Mandat;
import ca.vinaitsolution.telesoin.domain.partenaire.Partenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.ReglesDuTypeDePartenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.VersionDesReglesDuType;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

/**
 * Ce que partagent les cas d'utilisation des partenaires (ADR-0047) : les permissions, le partenaire au nom
 * duquel agit la personne, la portée d'équipe sur les mandats, le consentement au partage, le calendrier.
 *
 * <p>Refus par défaut. Une personne du partenaire n'agit qu'au nom du partenaire auquel son compte est
 * rattaché, s'il est actif et que les règles de son type ouvrent le portail, à l'heure et avec le second facteur
 * qu'elles exigent, et seulement pour les fonctions qu'elles ouvrent (critère 8.3, ADR-0141); elle ne voit que les
 * orientations qui lui sont adressées et les mandats qui lui sont confiés. Ce qui est hors de sa portée est
 * « introuvable ».
 */
final class AccesAuxPartenaires {

    static final String CONSULTER_LE_REPERTOIRE = "partenaires.repertoire.consulter";
    static final String CONSULTER_LES_MANDATS = "partenaires.mandats.consulter";
    static final String GERER_LES_MANDATS = "partenaires.mandats.gerer";

    private final SourcesDesPartenaires sources;
    private final PorteeDesEquipes portee;

    AccesAuxPartenaires(SourcesDesPartenaires sources) {
        this.sources = sources;
        this.portee = new PorteeDesEquipes(sources.ailleurs().organisation());
    }

    SourcesDesPartenaires sources() {
        return sources;
    }

    static void exigerLaConsultationDuRepertoire(ContexteAutorisation contexte) {
        contexte.exigerPermission("partenaires.repertoire.consulter", Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE,
                Role.ROLE_TS_ADMINISTRATION);
    }

    static void exigerLaGestionDuRepertoire(ContexteAutorisation contexte) {
        contexte.exigerPermission("partenaires.repertoire.gerer", Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_ADMINISTRATION);
    }

    static void exigerLeRattachementDesComptes(ContexteAutorisation contexte) {
        contexte.exigerPermission("partenaires.comptes.rattacher", Role.ROLE_TS_ADMINISTRATION);
    }

    static void exigerLaConsultationDesMandats(ContexteAutorisation contexte) {
        contexte.exigerPermission("partenaires.mandats.consulter", Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE);
    }

    static void exigerLaGestionDesMandats(ContexteAutorisation contexte) {
        contexte.exigerPermission("partenaires.mandats.gerer", Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE);
    }

    static void exigerLePortail(ContexteAutorisation contexte) {
        contexte.exigerPermission("partenaires.portail.utiliser", Role.ROLE_TS_PARTENAIRE);
    }

    /** Le partenaire de l'établissement, s'il existe. */
    Partenaire partenaire(ContexteAutorisation contexte, String identifiant) {
        return sources.partenaires().partenaire(contexte, cle(identifiant, "Partenaire"))
                .filter(trouve -> trouve.etablissement().equals(contexte.etablissement()))
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.partenaire.partenaire-introuvable",
                        "Partenaire introuvable : {{identifiant}}",
                        ParametreDeRefus.texte("identifiant", String.valueOf(identifiant))));
    }

    /** Le partenaire au nom duquel la personne agit, s'il en est un qui lui ouvre le portail. */
    Optional<Partenaire> partenaireDeLaPersonne(ContexteAutorisation contexte) {
        return auPortail(contexte).map(AuPortail::partenaire);
    }

    /**
     * Le partenaire au nom duquel la personne agit et les règles de son type, si ce type ouvre le portail. Les
     * conditions d'accès du type (heure, second facteur) ne sont pas vérifiées ici : voir {@link #exigerLePortailOuvert}.
     */
    Optional<AuPortail> auPortail(ContexteAutorisation contexte) {
        return sources.partenaires().rattachementActif(contexte, contexte.identifiantUtilisateur())
                .flatMap(compte -> sources.partenaires().partenaire(contexte, compte.partenaire()))
                .filter(Partenaire::estActif)
                .map(trouve -> new AuPortail(trouve, reglesDe(contexte, trouve.fiche().type())))
                .filter(trouve -> trouve.regles().ouvreLePortail());
    }

    /** Comme {@link #auPortail}, conditions d'accès du type remplies, ou le refus qui dit pourquoi le portail reste fermé. */
    AuPortail exigerLePortailOuvert(ContexteAutorisation contexte) {
        AuPortail trouve = auPortail(contexte).orElseThrow(() -> new AccesRefuse(
                "refus.application.partenaire.votre-compte-rattache-aucun-partenaire-actif",
                "Votre compte n'est rattaché à "
                + "aucun partenaire actif dont le type ouvre le portail : adressez-vous à l'établissement."));
        trouve.regles().exigerLesConditionsDAcces(LocalDateTime.now(horloge(contexte)),
                sources.regles().secondsFacteurs().actif(contexte.identifiantUtilisateur()));
        return trouve;
    }

    /** Le partenaire de la personne, portail ouvert et conditions d'accès remplies. */
    Partenaire exigerLePartenaireDeLaPersonne(ContexteAutorisation contexte) {
        return exigerLePortailOuvert(contexte).partenaire();
    }

    /** Le partenaire de la personne et les règles de son type, si son type ouvre cette fonction. */
    AuPortail exigerLaFonction(ContexteAutorisation contexte, FonctionDuPortail fonction) {
        AuPortail trouve = exigerLePortailOuvert(contexte);
        trouve.regles().exigerLaFonction(fonction);
        return trouve;
    }

    /** Vrai si la personne remplit, maintenant, les conditions d'accès de son type et qu'il ouvre cette fonction. */
    boolean peutUtiliser(ContexteAutorisation contexte, AuPortail auPortail, FonctionDuPortail fonction) {
        return auPortail.regles().ouvre(fonction) && auPortail.regles().accesPermis(LocalDateTime.now(horloge(contexte)),
                sources.regles().secondsFacteurs().actif(contexte.identifiantUtilisateur()));
    }

    /**
     * Les règles en vigueur de ce type de prestataire (critère 8.3, ADR-0141); un type que l'établissement n'a pas
     * encore réglé a les règles fermées : refus par défaut.
     */
    ReglesDuTypeDePartenaire reglesDe(ContexteAutorisation contexte, IdentifiantValeur type) {
        return sources.regles().versions().enVigueur(contexte, type).map(VersionDesReglesDuType::regles)
                .orElseGet(ReglesDuTypeDePartenaire::fermees);
    }

    /** Les règles du type du partenaire auquel ce mandat est confié. */
    ReglesDuTypeDePartenaire reglesDuMandat(ContexteAutorisation contexte, Mandat mandat) {
        return sources.partenaires().partenaire(contexte, mandat.partenaire())
                .map(trouve -> reglesDe(contexte, trouve.fiche().type()))
                .orElseGet(ReglesDuTypeDePartenaire::fermees);
    }

    /** Le partenaire au nom duquel la personne agit au portail, et les règles de son type. */
    record AuPortail(Partenaire partenaire, ReglesDuTypeDePartenaire regles) {
    }

    /** Vrai si l'usager admet, au moment de la lecture, le partage avec les partenaires (ADR-0028). */
    boolean admetLePartage(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return sources.ailleurs().consentements().admet(contexte.etablissement(), usager,
                TraitementSoumisAuConsentement.PARTENAIRES);
    }

    void exigerLePartage(ContexteAutorisation contexte, IdentifiantUsager usager) {
        sources.ailleurs().consentements().exiger(contexte.etablissement(), usager,
                TraitementSoumisAuConsentement.PARTENAIRES);
    }

    PorteeDeLecture porteeDe(ContexteAutorisation contexte, String permission) {
        return portee.de(contexte, permission);
    }

    /** Le mandat, s'il est de l'établissement et que la portée d'équipe de cette permission le couvre. */
    Mandat mandatDesEquipes(ContexteAutorisation contexte, String identifiant, String permission) {
        return sources.mandats().mandat(contexte, cle(identifiant, "Mandat"))
                .filter(trouve -> trouve.etablissement().equals(contexte.etablissement()))
                .filter(trouve -> porteeDe(contexte, permission).couvre(Optional.of(trouve.equipe())))
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.partenaire.mandat-introuvable",
                        "Mandat introuvable : {{identifiant}}",
                        ParametreDeRefus.texte("identifiant", String.valueOf(identifiant))));
    }

    /** Le mandat, s'il est confié à ce partenaire. */
    Mandat mandatDuPartenaire(ContexteAutorisation contexte, String identifiant, Partenaire partenaire) {
        return sources.mandats().mandat(contexte, cle(identifiant, "Mandat"))
                .filter(trouve -> trouve.partenaire().equals(partenaire.identifiant()))
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.partenaire.mandat-introuvable",
                        "Mandat introuvable : {{identifiant}}",
                        ParametreDeRefus.texte("identifiant", String.valueOf(identifiant))));
    }

    Clock horloge(ContexteAutorisation contexte) {
        return sources.calendrier().horlogeDe(contexte.etablissement());
    }

    Instant maintenant(ContexteAutorisation contexte) {
        return horloge(contexte).instant();
    }

    LocalDate aujourdhui(ContexteAutorisation contexte) {
        return LocalDate.now(horloge(contexte));
    }

    UUID nouvelIdentifiant() {
        return sources.identifiants().get();
    }

    static UUID cle(String identifiant, String nature) {
        try {
            return UUID.fromString(identifiant);
        } catch (IllegalArgumentException | NullPointerException malForme) {
            throw new RessourceIntrouvable("refus.application.partenaire.introuvable",
                    "{{nature}} introuvable : {{identifiant}}",
                    ParametreDeRefus.texte("nature", String.valueOf(nature)),
                    ParametreDeRefus.texte("identifiant", String.valueOf(identifiant)));
        }
    }
}
