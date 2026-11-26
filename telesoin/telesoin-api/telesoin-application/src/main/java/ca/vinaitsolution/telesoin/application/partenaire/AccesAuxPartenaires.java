package ca.vinaitsolution.telesoin.application.partenaire;

import ca.vinaitsolution.telesoin.application.organisation.PorteeDesEquipes;
import ca.vinaitsolution.telesoin.domain.consentement.TraitementSoumisAuConsentement;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.partenaire.Mandat;
import ca.vinaitsolution.telesoin.domain.partenaire.Partenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.ReferentielsDesPartenaires;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

/**
 * Ce que partagent les cas d'utilisation des partenaires (ADR-0047) : les permissions, le partenaire au nom
 * duquel agit la personne, la portée d'équipe sur les mandats, le consentement au partage, le calendrier.
 *
 * <p>Refus par défaut. Une personne du partenaire n'agit qu'au nom du partenaire auquel son compte est
 * rattaché, s'il est actif et que son type ouvre le portail; elle ne voit que les orientations qui lui sont
 * adressées et les mandats qui lui sont confiés. Ce qui est hors de sa portée est « introuvable ».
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
                .orElseThrow(() -> new RessourceIntrouvable("Partenaire introuvable : " + identifiant));
    }

    /** Le partenaire au nom duquel la personne agit, s'il en est un qui lui ouvre le portail. */
    Optional<Partenaire> partenaireDeLaPersonne(ContexteAutorisation contexte) {
        return sources.partenaires().rattachementActif(contexte, contexte.identifiantUtilisateur())
                .flatMap(compte -> sources.partenaires().partenaire(contexte, compte.partenaire()))
                .filter(Partenaire::estActif)
                .filter(trouve -> typePermet(contexte, trouve.fiche().type(), ReferentielsDesPartenaires.ACCES_AU_PORTAIL));
    }

    /** Comme {@link #partenaireDeLaPersonne}, ou le refus qui dit pourquoi le portail reste fermé. */
    Partenaire exigerLePartenaireDeLaPersonne(ContexteAutorisation contexte) {
        return partenaireDeLaPersonne(contexte).orElseThrow(() -> new AccesRefuse("refus.application.partenaire.votre-compte-rattache-aucun-partenaire-actif",
                "Votre compte n'est rattaché à "
                + "aucun partenaire actif dont le type ouvre le portail : adressez-vous à l'établissement."));
    }

    /** Vrai si l'attribut booléen du type de partenaire est vrai (règles propres à chaque type, critère 8.3). */
    boolean typePermet(ContexteAutorisation contexte, IdentifiantValeur type, String attribut) {
        return sources.referentiels().referentiel(contexte.etablissement(), ReferentielsDesPartenaires.TYPE)
                .valeur(type).attributVrai(attribut);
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
                .orElseThrow(() -> new RessourceIntrouvable("Mandat introuvable : " + identifiant));
    }

    /** Le mandat, s'il est confié à ce partenaire. */
    Mandat mandatDuPartenaire(ContexteAutorisation contexte, String identifiant, Partenaire partenaire) {
        return sources.mandats().mandat(contexte, cle(identifiant, "Mandat"))
                .filter(trouve -> trouve.partenaire().equals(partenaire.identifiant()))
                .orElseThrow(() -> new RessourceIntrouvable("Mandat introuvable : " + identifiant));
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
            throw new RessourceIntrouvable(nature + " introuvable : " + identifiant);
        }
    }
}
