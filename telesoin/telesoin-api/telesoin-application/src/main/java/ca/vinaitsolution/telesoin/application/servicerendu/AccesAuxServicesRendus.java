package ca.vinaitsolution.telesoin.application.servicerendu;

import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.servicerendu.OccurrencePrevue;
import ca.vinaitsolution.telesoin.domain.servicerendu.ReglesDesServicesRendus;
import ca.vinaitsolution.telesoin.domain.servicerendu.ServiceRendu;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Ce que partagent les cas d'utilisation des services rendus : permissions, portée d'équipe, calendrier
 * de l'établissement (ADR-0043).
 *
 * <p>Une occurrence se voit par celui qui y participe, ou par une permission que le rôle peut limiter aux
 * équipes de la personne (FONC-T01). Hors de cette portée, elle est « introuvable » plutôt que
 * « refusée », pour ne pas confirmer son existence.
 */
final class AccesAuxServicesRendus {

    static final String CONSULTER = "services-rendus.services.consulter";
    static final String CONFIRMER = "services-rendus.services.confirmer";
    static final String SAISIR = "services-rendus.services.saisir";
    static final String PROPOSER = "services-rendus.corrections.proposer";
    static final String APPROUVER = "services-rendus.corrections.approuver";
    static final String ECARTS = "services-rendus.ecarts.consulter";
    static final String CONFIRMER_POUR_UN_PARTENAIRE = "services-rendus.services.confirmer-pour-un-partenaire";
    static final String RECUEILLIR_LA_SIGNATURE = "services-rendus.services.recueillir-la-signature-de-l-usager";
    static final String CONFIRMER_PAR_GEOLOCALISATION = "services-rendus.services.confirmer-par-geolocalisation";
    static final String CONSIGNER_UN_APPEL = "services-rendus.services.consigner-un-appel-de-confirmation";

    private final SourcesDesServicesRendus sources;

    AccesAuxServicesRendus(SourcesDesServicesRendus sources) {
        this.sources = sources;
    }

    SourcesDesServicesRendus sources() {
        return sources;
    }

    static void exigerLaConsultation(ContexteAutorisation contexte) {
        contexte.exigerPermission("services-rendus.services.consulter", Role.ROLE_TS_INTERVENANT,
                Role.ROLE_TS_PILOTAGE);
    }

    static void exigerLaProposition(ContexteAutorisation contexte) {
        contexte.exigerPermission("services-rendus.corrections.proposer", Role.ROLE_TS_INTERVENANT,
                Role.ROLE_TS_PILOTAGE);
    }

    static void exigerLApprobation(ContexteAutorisation contexte) {
        contexte.exigerPermission("services-rendus.corrections.approuver", Role.ROLE_TS_PILOTAGE);
    }

    static void exigerLesEcarts(ContexteAutorisation contexte) {
        contexte.exigerPermission("services-rendus.ecarts.consulter", Role.ROLE_TS_PILOTAGE);
    }

    /** L'occurrence, si elle existe dans l'établissement et que la personne y participe ou que sa portée la couvre. */
    OccurrencePrevue occurrence(ContexteAutorisation contexte, String identifiant, String permission) {
        return visible(contexte, cle(identifiant, "Occurrence"), permission)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.servicerendu.occurrence-introuvable",
                        "Occurrence introuvable : {{identifiant}}",
                        ParametreDeRefus.texte("identifiant", String.valueOf(identifiant))));
    }

    /** L'occurrence, si elle est de l'établissement et que la personne y participe ou que sa portée la couvre. */
    Optional<OccurrencePrevue> visible(ContexteAutorisation contexte, UUID occurrence, String permission) {
        return sources.ailleurs().occurrences().occurrence(contexte, occurrence)
                .filter(trouvee -> trouvee.etablissement().equals(contexte.etablissement()))
                .filter(trouvee -> participe(contexte, trouvee) || couvre(contexte, permission, trouvee.equipe()));
    }

    /**
     * Vrai si la personne agit au nom d'un partenaire (critère 8.5, ADR-0047) : elle ne voit alors que les
     * occurrences de ses mandats, par {@link #occurrenceDuPartenaire}.
     */
    static boolean agitPourUnPartenaire(ContexteAutorisation contexte) {
        return contexte.possedePermission("services-rendus.services.confirmer-pour-un-partenaire",
                Role.ROLE_TS_PARTENAIRE);
    }

    /** Vrai si un mandat de la personne, au nom de son partenaire, couvre l'occurrence. */
    boolean mandatCouvre(ContexteAutorisation contexte, OccurrencePrevue prevue) {
        return agitPourUnPartenaire(contexte) && sources.ailleurs().mandats().deLaPersonne(contexte).stream()
                .anyMatch(mandat -> mandat.couvre(prevue));
    }

    /** L'occurrence, si un mandat de la personne la couvre; « introuvable » sinon. */
    OccurrencePrevue occurrenceDuPartenaire(ContexteAutorisation contexte, String identifiant) {
        return sources.ailleurs().occurrences().occurrence(contexte, cle(identifiant, "Occurrence"))
                .filter(trouvee -> trouvee.etablissement().equals(contexte.etablissement()))
                .filter(trouvee -> mandatCouvre(contexte, trouvee))
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.servicerendu.occurrence-introuvable",
                        "Occurrence introuvable : {{identifiant}}",
                        ParametreDeRefus.texte("identifiant", String.valueOf(identifiant))));
    }

    /** Un service rendu et l'occurrence qu'il confirme. */
    record Suivi(ServiceRendu service, OccurrencePrevue prevue) {
    }

    /** Le service rendu et son occurrence, dans la portée de la personne. */
    Suivi suivi(ContexteAutorisation contexte, String identifiant, String permission) {
        ServiceRendu service = sources.services().parIdentifiant(contexte, cle(identifiant, "Service rendu"))
                .filter(trouve -> trouve.entete().etablissement().equals(contexte.etablissement()))
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.servicerendu.service-rendu-introuvable",
                        "Service rendu introuvable : {{identifiant}}",
                        ParametreDeRefus.texte("identifiant", String.valueOf(identifiant))));
        return new Suivi(service, occurrence(contexte, service.entete().occurrence().toString(), permission));
    }

    static boolean participe(ContexteAutorisation contexte, OccurrencePrevue prevue) {
        return prevue.intervenants().contains(contexte.identifiantUtilisateur());
    }

    /** La permission couvre l'équipe : sans limite, ou limitée aux équipes dont la personne est membre. */
    boolean couvre(ContexteAutorisation contexte, String permission, IdentifiantEquipe equipe) {
        return !contexte.estLimiteeALEquipe(permission) || mesEquipes(contexte).contains(equipe);
    }

    /** Les équipes actives que la permission couvre : toutes, ou les siennes si elle est limitée. */
    List<Equipe> equipesCouvertes(ContexteAutorisation contexte, String permission) {
        List<Equipe> actives = sources.ailleurs().organisation().equipes(contexte, null).stream()
                .filter(Equipe::estActive).toList();
        if (!contexte.estLimiteeALEquipe(permission)) {
            return actives;
        }
        Set<IdentifiantEquipe> miennes = mesEquipes(contexte);
        return actives.stream().filter(equipe -> miennes.contains(equipe.identifiant())).toList();
    }

    private Set<IdentifiantEquipe> mesEquipes(ContexteAutorisation contexte) {
        return sources.ailleurs().organisation().equipesDe(contexte, contexte.identifiantUtilisateur()).stream()
                .filter(Equipe::estActive).map(Equipe::identifiant).collect(Collectors.toSet());
    }

    ReglesDesServicesRendus regles(ContexteAutorisation contexte) {
        return sources.regles().apply(contexte.etablissement());
    }

    Clock horloge(ContexteAutorisation contexte) {
        return sources.calendrier().horlogeDe(contexte.etablissement());
    }

    Instant maintenant(ContexteAutorisation contexte) {
        return horloge(contexte).instant();
    }

    ZoneId fuseau(ContexteAutorisation contexte) {
        return horloge(contexte).getZone();
    }

    UUID nouvelIdentifiant() {
        return sources.identifiants().get();
    }

    static UUID cle(String identifiant, String nature) {
        try {
            return UUID.fromString(identifiant);
        } catch (IllegalArgumentException | NullPointerException malForme) {
            throw new RessourceIntrouvable("refus.application.servicerendu.introuvable",
                    "{{nature}} introuvable : {{identifiant}}",
                    ParametreDeRefus.texte("nature", String.valueOf(nature)),
                    ParametreDeRefus.texte("identifiant", String.valueOf(identifiant)));
        }
    }
}
