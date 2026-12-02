package ca.vinaitsolution.telesoin.application.planification;

import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Ce que partagent les cas d'utilisation de la planification : les permissions, la portée d'équipe, le
 * calendrier de l'établissement (ADR-0040).
 *
 * <p>Deux cercles, comme pour les horaires (ADR-0033). <strong>Soi-même</strong> : chacun lit son agenda.
 * <strong>Les autres</strong> : l'agenda d'un collègue ou d'une équipe, la planification et les
 * compétences s'exercent par une permission propre, que le rôle peut limiter à ses équipes (FONC-T01). Un
 * intervenant qui n'est membre d'aucune équipe active est inconnu : on n'assigne pas un compte qui n'existe
 * pas dans l'organisation.
 */
final class AccesALaPlanification {

    static final String AGENDA = "planification.agenda.consulter";
    static final String EQUIPE = "planification.equipe.consulter";
    static final String PLANIFIER = "planification.interventions.planifier";
    static final String REALISER = "planification.interventions.realiser";
    static final String COMPETENCES = "planification.competences.gerer";
    static final String CONTINUITE = "planification.continuite.gerer";
    static final String DEROGER = "planification.conflits.deroger";

    private final SourcesDeLaPlanification sources;

    AccesALaPlanification(SourcesDeLaPlanification sources) {
        this.sources = sources;
    }

    SourcesDeLaPlanification sources() {
        return sources;
    }

    static void exigerSonAgenda(ContexteAutorisation contexte) {
        contexte.exigerPermission("planification.agenda.consulter", Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE);
    }

    static void exigerLaVueDEquipe(ContexteAutorisation contexte) {
        contexte.exigerPermission("planification.equipe.consulter", Role.ROLE_TS_PILOTAGE);
    }

    static void exigerLaPlanification(ContexteAutorisation contexte) {
        contexte.exigerPermission("planification.interventions.planifier", Role.ROLE_TS_PILOTAGE);
    }

    /** Remplacer, suspendre et reprendre, transférer une charge (critères 2.7, 5.5, 5.11, 5.12, ADR-0044). */
    static void exigerLaContinuite(ContexteAutorisation contexte) {
        contexte.exigerPermission("planification.continuite.gerer", Role.ROLE_TS_PILOTAGE);
    }

    /**
     * Vrai si la personne peut lever un conflit bloquant par une dérogation motivée (US-585, ADR-0184). Une simple
     * lecture : la dérogation n'est jamais exigée, elle s'offre ou non dans le refus.
     */
    static boolean peutDeroger(ContexteAutorisation contexte) {
        return contexte.possedePermission("planification.conflits.deroger", Role.ROLE_TS_PILOTAGE);
    }

    static void exigerLaGestionDesCompetences(ContexteAutorisation contexte) {
        contexte.exigerPermission("planification.competences.gerer", Role.ROLE_TS_PILOTAGE);
    }

    /** Une équipe active de l'établissement, que la portée de cette permission couvre. */
    Equipe equipe(ContexteAutorisation contexte, UUID identifiant, String permission) {
        Equipe equipe = sources.organisation().equipe(contexte, new IdentifiantEquipe(identifiant))
                .filter(Equipe::estActive)
                .filter(trouvee -> !contexte.estLimiteeALEquipe(permission)
                        || trouvee.compte(contexte.identifiantUtilisateur()))
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.planification.equipe-introuvable",
                        "Équipe introuvable : {{identifiant}}",
                        ParametreDeRefus.texte("identifiant", String.valueOf(identifiant))));
        contexte.exigerMemeEtablissement(equipe.etablissement());
        return equipe;
    }

    /** Refuse un geste sur une équipe hors de la portée de cette permission. */
    void exigerLEquipeCouverte(ContexteAutorisation contexte, IdentifiantEquipe equipe, String permission) {
        if (contexte.estLimiteeALEquipe(permission) && !mesEquipes(contexte).contains(equipe)) {
            throw new AccesRefuse("refus.application.planification.intervention-releve-equipe-dont-vous-etes-membre",
                    "Cette intervention relève d'une équipe dont vous n'êtes pas membre : votre rôle "
                    + "limite ce geste à vos équipes.");
        }
    }

    /** L'intervenant est membre d'une équipe active; la portée, si elle est limitée, partage une équipe avec lui. */
    String intervenantCouvert(ContexteAutorisation contexte, String intervenant, String permission) {
        String vise = intervenant == null ? "" : intervenant.strip();
        List<Equipe> actives = sources.organisation().equipes(contexte, null).stream().filter(Equipe::estActive)
                .toList();
        Set<IdentifiantEquipe> siennes = actives.stream().filter(equipe -> equipe.compte(vise))
                .map(Equipe::identifiant).collect(Collectors.toSet());
        if (siennes.isEmpty()) {
            throw new RessourceIntrouvable("refus.application.planification.intervenant-introuvable-organisation",
                    "Intervenant introuvable dans l'organisation : {{intervenant}}",
                    ParametreDeRefus.texte("intervenant", String.valueOf(intervenant)));
        }
        if (contexte.estLimiteeALEquipe(permission) && siennes.stream().noneMatch(mesEquipes(contexte)::contains)) {
            throw new AccesRefuse("refus.application.planification.intervenant-membre-aucune-vos-equipes-votre-role",
                    "Cet intervenant n'est membre d'aucune de vos équipes : votre rôle limite ce geste "
                    + "à vos équipes.");
        }
        return vise;
    }

    /**
     * Les intervenants que cette permission couvre : les membres des équipes actives de l'établissement, ou de ses
     * seules équipes si le rôle limite la permission à elles.
     */
    Set<String> intervenantsCouverts(ContexteAutorisation contexte, String permission) {
        Set<IdentifiantEquipe> miennes = contexte.estLimiteeALEquipe(permission) ? mesEquipes(contexte) : null;
        return sources.organisation().equipes(contexte, null).stream().filter(Equipe::estActive)
                .filter(equipe -> miennes == null || miennes.contains(equipe.identifiant()))
                .flatMap(equipe -> equipe.membres().stream()).collect(Collectors.toSet());
    }

    /** L'usager existe dans l'établissement, et relève de la portée de cette permission. */
    void exigerLUsager(ContexteAutorisation contexte, IdentifiantUsager usager, String permission) {
        sources.dossiers().usagers().parIdentifiant(contexte, usager)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.planification.usager-introuvable",
                        "Usager introuvable."));
        sources.dossiers().portee().exiger(contexte, permission, usager);
    }

    private Set<IdentifiantEquipe> mesEquipes(ContexteAutorisation contexte) {
        return sources.organisation().equipesDe(contexte, contexte.identifiantUtilisateur()).stream()
                .filter(Equipe::estActive).map(Equipe::identifiant).collect(Collectors.toSet());
    }

    Clock horloge(ContexteAutorisation contexte) {
        return sources.calendrier().horlogeDe(contexte.etablissement());
    }

    ZoneId fuseau(ContexteAutorisation contexte) {
        return horloge(contexte).getZone();
    }

    LocalDate aujourdHui(ContexteAutorisation contexte) {
        return LocalDate.now(horloge(contexte));
    }

    UUID nouvelIdentifiant() {
        return sources.identifiants().get();
    }

    static UUID cle(String identifiant, String nature) {
        try {
            return UUID.fromString(identifiant);
        } catch (IllegalArgumentException | NullPointerException malForme) {
            throw new RessourceIntrouvable("refus.application.planification.introuvable",
                    "{{nature}} introuvable : {{identifiant}}",
                    ParametreDeRefus.texte("nature", String.valueOf(nature)),
                    ParametreDeRefus.texte("identifiant", String.valueOf(identifiant)));
        }
    }
}
