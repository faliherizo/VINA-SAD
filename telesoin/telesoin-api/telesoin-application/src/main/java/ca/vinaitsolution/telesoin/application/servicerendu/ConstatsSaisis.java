package ca.vinaitsolution.telesoin.application.servicerendu;

import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.organisation.ReferentielsDeLOrganisation;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import ca.vinaitsolution.telesoin.domain.servicerendu.ConstatDuService;
import ca.vinaitsolution.telesoin.domain.servicerendu.Justification;
import ca.vinaitsolution.telesoin.domain.servicerendu.NatureDeRealisation;
import ca.vinaitsolution.telesoin.domain.servicerendu.OccurrencePrevue;
import ca.vinaitsolution.telesoin.domain.servicerendu.PreuveDeConfirmation;
import ca.vinaitsolution.telesoin.domain.servicerendu.Realisation;
import ca.vinaitsolution.telesoin.domain.servicerendu.ReferentielsDesServicesRendus;
import ca.vinaitsolution.telesoin.domain.servicerendu.Signature;
import ca.vinaitsolution.telesoin.domain.servicerendu.Statut;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * La saisie d'un constat, traduite pour le domaine (critères 7.1 à 7.3) : chaque valeur choisie — le mode de
 * réalisation compris (addenda 3, Q19; ADR-0233) — est une valeur active des référentiels de l'établissement; la nature vient du statut, l'exigence d'une précision
 * du motif. Les heures locales se lisent au fuseau de l'établissement.
 */
final class ConstatsSaisis {

    private final AccesAuxServicesRendus acces;

    ConstatsSaisis(AccesAuxServicesRendus acces) {
        this.acces = acces;
    }

    ConstatDuService constat(ContexteAutorisation contexte, OccurrencePrevue prevue, CommandeConstat commande) {
        if (commande == null) {
            throw new RegleMetierViolee("refus.application.servicerendu.dites-advenu-service",
                    "Dites ce qu'il est advenu du service.");
        }
        ValeurDeReferentiel statut = active(contexte, ReferentielsDesServicesRendus.STATUT, commande.statut());
        NatureDeRealisation nature = statut.attribut(ReferentielsDesServicesRendus.ATTRIBUT_NATURE)
                .map(NatureDeRealisation::valueOf)
                .orElseThrow(() -> new RegleMetierViolee("refus.application.servicerendu.statut-declare-sa-nature-faites-preciser",
                        "Ce statut ne déclare pas sa nature : faites-la préciser au "
                        + "référentiel."));
        IdentifiantValeur service = commande.service() == null ? prevue.service()
                : active(contexte, ReferentielsDeLOrganisation.SERVICE_OFFERT, commande.service()).id();
        ConstatDuService constat = new ConstatDuService(
                new Statut(statut.id(), nature), service,
                realisation(contexte, prevue, commande, nature), justification(contexte, commande));
        acces.regles(contexte).justification().exigerJustifie(constat);
        constat.exigerAccompliAvant(acces.maintenant(contexte));
        return constat;
    }

    Signature signature(ContexteAutorisation contexte, CommandeConstat commande,
                        Optional<PreuveDeConfirmation> preuve) {
        return new Signature(contexte.identifiantUtilisateur(), acces.maintenant(contexte), commande.mode(),
                Optional.ofNullable(commande.provenance()), preuve);
    }

    /** La réalisation d'un service rendu; une saisie de période sur un service qui n'a pas eu lieu est refusée. */
    private Optional<Realisation> realisation(ContexteAutorisation contexte, OccurrencePrevue prevue,
                                              CommandeConstat commande, NatureDeRealisation nature) {
        List<UUID> taches = commande.taches() == null ? List.of() : commande.taches();
        boolean saisie = commande.debut() != null || commande.fin() != null || commande.dureeMinutes() != null
                || !taches.isEmpty() || commande.modeDeRealisation() != null;
        if (!nature.aEteRendu()) {
            if (saisie) {
                throw new RegleMetierViolee("refus.application.servicerendu.service-eu-lieu-porte-ni-periode-ni-duree-ni",
                        "Un service qui n'a pas eu lieu ne porte ni période, ni durée, ni tâche.");
            }
            return Optional.empty();
        }
        ZoneId fuseau = acces.fuseau(contexte);
        Intervalle periode = commande.debut() == null || commande.fin() == null ? null
                : new Intervalle(instant(commande.debut(), fuseau), instant(commande.fin(), fuseau));
        Duration duree = commande.dureeMinutes() != null ? Duration.ofMinutes(commande.dureeMinutes())
                : Optional.ofNullable(periode).map(Intervalle::duree).orElse(null);
        String lieu = commande.lieu() == null || commande.lieu().isBlank() ? prevue.lieu() : commande.lieu();
        Set<IdentifiantValeur> realisees = taches.stream()
                .map(tache -> active(contexte, ReferentielsDesServicesRendus.TACHE, tache).id())
                .collect(Collectors.toSet());
        return Optional.of(new Realisation(periode, duree, lieu, realisees, mode(contexte, commande)));
    }

    /** Le mode de réalisation dit (addenda 3, Q19) : une valeur active de l'établissement, ou non précisé. */
    private Optional<IdentifiantValeur> mode(ContexteAutorisation contexte, CommandeConstat commande) {
        return Optional.ofNullable(commande.modeDeRealisation())
                .map(mode -> active(contexte, ReferentielsDesServicesRendus.MODE_DE_REALISATION, mode).id());
    }

    private Optional<Justification> justification(ContexteAutorisation contexte, CommandeConstat commande) {
        if (commande.motif() == null) {
            return Optional.empty();
        }
        ValeurDeReferentiel motif = active(contexte, ReferentielsDesServicesRendus.MOTIF, commande.motif());
        return Optional.of(Justification.selon(motif.id(),
                motif.attributVrai(ReferentielsDesServicesRendus.ATTRIBUT_PRECISION_EXIGEE), commande.precision()));
    }

    private ValeurDeReferentiel active(ContexteAutorisation contexte, String type, UUID id) {
        ConsulterLesReferentiels referentiels = acces.sources().referentiels();
        return referentiels.exigerActive(contexte.etablissement(), type, id);
    }

    private static Instant instant(LocalDateTime local, ZoneId fuseau) {
        return local.atZone(fuseau).toInstant();
    }
}
