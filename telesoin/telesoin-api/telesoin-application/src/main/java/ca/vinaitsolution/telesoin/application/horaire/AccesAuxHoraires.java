package ca.vinaitsolution.telesoin.application.horaire;

import ca.vinaitsolution.telesoin.domain.horaire.HoraireType;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.organisation.PortDAttache;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Ce que partagent les cas d'utilisation des horaires : les permissions, la portée d'équipe, le
 * calendrier de l'établissement (ADR-0033).
 *
 * <p>Deux cercles. <strong>Soi-même</strong> : chacun lit son horaire et déclare ses absences, s'il en
 * a la permission. <strong>Les autres</strong> : on lit l'horaire d'un collègue ou on le gère par une
 * permission propre, que le rôle peut limiter à ses équipes (FONC-T01) — l'intervenant visé doit alors
 * être membre d'une équipe active dont on est membre. Un intervenant qui n'est ni membre d'une équipe ni
 * attaché à une unité est inconnu : on ne fixe pas l'horaire d'un compte qui n'existe pas dans
 * l'organisation.
 */
final class AccesAuxHoraires {

    static final String MON_HORAIRE = "horaires.mon-horaire.consulter";
    static final String DECLARER = "horaires.absences.declarer";
    static final String EQUIPE = "horaires.equipe.consulter";
    static final String GERER = "horaires.horaires.gerer";

    private final SourcesDesHoraires sources;

    AccesAuxHoraires(SourcesDesHoraires sources) {
        this.sources = sources;
    }

    SourcesDesHoraires sources() {
        return sources;
    }

    static void exigerMonHoraire(ContexteAutorisation contexte) {
        contexte.exigerPermission("horaires.mon-horaire.consulter", Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE,
                Role.ROLE_TS_INSCRIPTION);
    }

    static void exigerLaDeclaration(ContexteAutorisation contexte) {
        contexte.exigerPermission("horaires.absences.declarer", Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE,
                Role.ROLE_TS_INSCRIPTION);
    }

    static boolean peutDeclarer(ContexteAutorisation contexte) {
        return contexte.possedePermission("horaires.absences.declarer", Role.ROLE_TS_INTERVENANT,
                Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_INSCRIPTION);
    }

    static void exigerLaVueDEquipe(ContexteAutorisation contexte) {
        contexte.exigerPermission("horaires.equipe.consulter", Role.ROLE_TS_PILOTAGE);
    }

    static void exigerLaGestion(ContexteAutorisation contexte) {
        contexte.exigerPermission("horaires.horaires.gerer", Role.ROLE_TS_PILOTAGE);
    }

    /** Lire l'horaire d'un autre intervenant : la vue d'équipe, dans sa portée, sur un intervenant connu. */
    void exigerLaLectureDe(ContexteAutorisation contexte, String intervenant) {
        exigerLaVueDEquipe(contexte);
        exigerConnuEtCouvert(contexte, EQUIPE, intervenant);
    }

    /** Gérer l'horaire ou les absences d'un intervenant : la gestion, dans sa portée, sur un intervenant connu. */
    void exigerLaGestionDe(ContexteAutorisation contexte, String intervenant) {
        exigerLaGestion(contexte);
        exigerConnuEtCouvert(contexte, GERER, intervenant);
    }

    private void exigerConnuEtCouvert(ContexteAutorisation contexte, String permission, String intervenant) {
        if (intervenant == null || !intervenantsConnus(contexte).contains(intervenant.strip())) {
            throw new RessourceIntrouvable("refus.application.horaire.intervenant-introuvable-organisation",
                    "Intervenant introuvable dans l'organisation : {{intervenant}}",
                    ParametreDeRefus.texte("intervenant", String.valueOf(intervenant)));
        }
        if (!couvre(contexte, permission, intervenant.strip())) {
            throw new AccesRefuse("refus.application.horaire.intervenant-membre-aucune-vos-equipes-votre-role",
                    "Cet intervenant n'est membre d'aucune de vos équipes : votre rôle limite ce geste "
                    + "à vos équipes.");
        }
    }

    /** Vrai si la portée de cette permission couvre l'intervenant : tout l'établissement, ou ses équipes. */
    boolean couvre(ContexteAutorisation contexte, String permission, String intervenant) {
        if (!contexte.estLimiteeALEquipe(permission)) {
            return true;
        }
        Set<IdentifiantEquipe> miennes = equipesActivesDe(contexte, contexte.identifiantUtilisateur());
        return equipesActivesDe(contexte, intervenant).stream().anyMatch(miennes::contains);
    }

    /** Vrai si la portée de cette permission couvre l'équipe. */
    boolean couvreLEquipe(ContexteAutorisation contexte, String permission, Equipe equipe) {
        return !contexte.estLimiteeALEquipe(permission) || equipe.compte(contexte.identifiantUtilisateur());
    }

    /** Les membres des équipes actives et les intervenants attachés à une unité, par identifiant. */
    Set<String> intervenantsConnus(ContexteAutorisation contexte) {
        Set<String> connus = new TreeSet<>();
        sources.organisation().equipes(contexte, null).stream().filter(Equipe::estActive)
                .forEach(equipe -> connus.addAll(equipe.membres()));
        sources.ports().tous(contexte).stream().map(PortDAttache::intervenant).forEach(connus::add);
        return connus;
    }

    /** Une équipe de l'établissement, que la portée couvre. */
    Equipe equipe(ContexteAutorisation contexte, UUID identifiant, String permission) {
        Equipe equipe = sources.organisation().equipe(contexte, new IdentifiantEquipe(identifiant))
                .filter(trouvee -> couvreLEquipe(contexte, permission, trouvee))
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.horaire.equipe-introuvable",
                        "Équipe introuvable : {{identifiant}}",
                        ParametreDeRefus.texte("identifiant", String.valueOf(identifiant))));
        contexte.exigerMemeEtablissement(equipe.etablissement());
        return equipe;
    }

    private Set<IdentifiantEquipe> equipesActivesDe(ContexteAutorisation contexte, String intervenant) {
        return sources.organisation().equipesDe(contexte, intervenant).stream().filter(Equipe::estActive)
                .map(Equipe::identifiant).collect(Collectors.toSet());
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

    HoraireType.Acte acte(ContexteAutorisation contexte) {
        Clock horloge = horloge(contexte);
        return new HoraireType.Acte(contexte.identifiantUtilisateur(), horloge.instant(), LocalDate.now(horloge));
    }

    UUID nouvelIdentifiant() {
        return sources.identifiants().get();
    }

    static UUID cle(String identifiant, String nature) {
        try {
            return UUID.fromString(identifiant);
        } catch (IllegalArgumentException | NullPointerException malForme) {
            throw new RessourceIntrouvable("refus.application.horaire.introuvable",
                    "{{nature}} introuvable : {{identifiant}}",
                    ParametreDeRefus.texte("nature", String.valueOf(nature)),
                    ParametreDeRefus.texte("identifiant", String.valueOf(identifiant)));
        }
    }
}
