package ca.vinaitsolution.telesoin.domain.continuite;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.planification.MotifDeChangement;
import ca.vinaitsolution.telesoin.domain.planification.OccurrenceDIntervention;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * La suspension des services d'un usager (critère 5.11 du Devis, ADR-0044) : hospitalisation, absence,
 * refus temporaire… Elle a un motif du référentiel, une période — à compter d'un jour, jusqu'à un jour ou
 * jusqu'à nouvel ordre —, et vise tous les services de l'usager ou certains seulement.
 *
 * <p>Elle tient en attente les occurrences à venir qu'elle vise, sans les annuler ni les supprimer, et
 * garde la liste de celles qu'elle a touchées; la reprise, une fois, rend les occurrences à compter de
 * son jour. Celles d'avant restent suspendues : elles n'ont pas eu lieu, et l'agenda le dit.
 *
 * @param services     les services visés; vide pour tous les services de l'usager
 * @param suspendues   les occurrences que la suspension a tenues en attente
 * @param reprises     les occurrences que la reprise a rendues
 */
public record SuspensionDesServices(UUID identifiant, IdentifiantEtablissement etablissement,
                                    IdentifiantUsager usager, MotifDeChangement motif, Periode periode,
                                    Set<IdentifiantValeur> services, Geste geste, Optional<Reprise> reprise,
                                    List<UUID> suspendues, List<UUID> reprises) {

    /** Du premier jour suspendu au dernier, compris; sans dernier jour, jusqu'à la reprise. */
    public record Periode(LocalDate du, Optional<LocalDate> au) {

        public Periode {
            if (du == null) {
                throw new RegleMetierViolee("refus.domaine.continuite.suspension-dit-compter-quel-jour",
                        "Une suspension dit à compter de quel jour.");
            }
            au = au == null ? Optional.empty() : au;
            if (au.filter(dernier -> dernier.isBefore(du)).isPresent()) {
                throw new RegleMetierViolee("refus.domaine.continuite.dernier-jour-suspendu-precede-premier",
                        "Le dernier jour suspendu ne précède pas le premier.");
            }
        }

        public boolean contient(LocalDate jour) {
            return !jour.isBefore(du) && au.map(dernier -> !jour.isAfter(dernier)).orElse(true);
        }
    }

    public SuspensionDesServices {
        if (identifiant == null || etablissement == null || usager == null) {
            throw new RegleMetierViolee("refus.domaine.continuite.suspension-vise-usager-etablissement",
                    "Une suspension vise un usager de l'établissement.");
        }
        if (motif == null || periode == null || geste == null) {
            throw new RegleMetierViolee("refus.domaine.continuite.suspension-motif-periode-auteur-date",
                    "Une suspension a un motif, une période, un auteur et une date.");
        }
        services = services == null ? Set.of() : Set.copyOf(services);
        reprise = reprise == null ? Optional.empty() : reprise;
        suspendues = suspendues == null ? List.of() : List.copyOf(suspendues);
        reprises = reprises == null ? List.of() : List.copyOf(reprises);
    }

    /** Une suspension nouvelle, qui ne commence pas dans le passé au calendrier de l'établissement. */
    public static SuspensionDesServices nouvelle(UUID identifiant, IdentifiantEtablissement etablissement,
                                                 IdentifiantUsager usager, Visee visee, LocalDate aujourdHui) {
        if (visee.periode().du().isBefore(aujourdHui)) {
            throw new RegleMetierViolee("refus.domaine.continuite.suspension-commence-passe-qui-eu-lieu-suspend",
                    "Une suspension ne commence pas dans le passé : ce qui a eu lieu ne se "
                    + "suspend pas. Choisissez aujourd'hui ou plus tard.");
        }
        return new SuspensionDesServices(identifiant, etablissement, usager, visee.motif(), visee.periode(),
                visee.services(), visee.geste(), Optional.empty(), List.of(), List.of());
    }

    /** Ce que vise une suspension nouvelle : motif, période, services, et qui la décide. */
    public record Visee(MotifDeChangement motif, Periode periode, Set<IdentifiantValeur> services, Geste geste) {

        public Visee {
            if (motif == null || periode == null || geste == null) {
                throw new RegleMetierViolee("refus.domaine.continuite.suspension-motif-periode-auteur-date",
                        "Une suspension a un motif, une période, un auteur et une date.");
            }
        }
    }

    /**
     * Vrai si la suspension tient cette occurrence en attente : une occurrence prévue de l'usager, à venir,
     * dans la période, d'un service visé.
     *
     * @param service le service de l'intervention de l'occurrence
     */
    public boolean vise(OccurrenceDIntervention occurrence, IdentifiantValeur service, Instant maintenant) {
        return occurrence.usager().filter(usager::equals).isPresent()
                && occurrence.estPrevue()
                && !occurrence.periode().debut().isBefore(maintenant)
                && periode.contient(occurrence.jour())
                && (services.isEmpty() || services.contains(service));
    }

    /** La même suspension, avec les occurrences qu'elle a tenues en attente. */
    public SuspensionDesServices touchant(List<UUID> occurrences) {
        List<UUID> toutes = new ArrayList<>(suspendues);
        toutes.addAll(occurrences);
        return new SuspensionDesServices(identifiant, etablissement, usager, motif, periode, services, geste, reprise,
                toutes, reprises);
    }

    /** Vrai tant que la suspension n'est ni reprise ni échue. */
    public boolean estEnCours(LocalDate aujourdHui) {
        return reprise.isEmpty() && periode.au().map(dernier -> !dernier.isBefore(aujourdHui)).orElse(true);
    }

    /**
     * La même suspension, reprise à compter d'un jour qui n'est ni passé ni antérieur à son début, et qui
     * tombe avant sa fin s'il y en a une : une suspension échue n'a plus rien à reprendre.
     */
    public SuspensionDesServices reprendre(Reprise laReprise, LocalDate aujourdHui) {
        if (laReprise == null) {
            throw new RegleMetierViolee("refus.domaine.continuite.reprise-dit-compter-quel-jour-services-reprennent",
                    "Une reprise dit à compter de quel jour les services reprennent.");
        }
        if (reprise.isPresent()) {
            throw new RegleMetierViolee("refus.domaine.continuite.ces-services-ont-deja-repris",
                    "Ces services ont déjà repris.");
        }
        if (!estEnCours(aujourdHui)) {
            throw new RegleMetierViolee("refus.domaine.continuite.suspension-pris-fin-plus-rien-reprendre",
                    "Cette suspension a pris fin : il n'y a plus rien à reprendre.");
        }
        if (laReprise.le().isBefore(aujourdHui) || laReprise.le().isBefore(periode.du())) {
            throw new RegleMetierViolee("refus.domaine.continuite.services-reprennent-aujourd-hui-plus-tard-avant",
                    "Les services reprennent aujourd'hui ou plus tard, et pas avant le début de "
                    + "la suspension.");
        }
        if (periode.au().filter(dernier -> laReprise.le().isAfter(dernier)).isPresent()) {
            throw new RegleMetierViolee("refus.domaine.continuite.suspension-prend-fin-meme-avant-jour-reprise",
                    "La suspension prend fin d'elle-même avant ce jour : la reprise tombe dans "
                    + "sa période.");
        }
        return new SuspensionDesServices(identifiant, etablissement, usager, motif, periode, services, geste,
                Optional.of(laReprise), suspendues, reprises);
    }

    /** Vrai si la reprise rend cette occurrence : tenue par cette suspension, à compter du jour de reprise. */
    public boolean rend(OccurrenceDIntervention occurrence) {
        return reprise.isPresent() && occurrence.estActive()
                && occurrence.suspensionEventuelle().filter(identifiant::equals).isPresent()
                && !occurrence.jour().isBefore(reprise.get().le());
    }

    /** La même suspension, avec les occurrences que sa reprise a rendues. */
    public SuspensionDesServices rendant(List<UUID> occurrences) {
        List<UUID> toutes = new ArrayList<>(reprises);
        toutes.addAll(occurrences);
        return new SuspensionDesServices(identifiant, etablissement, usager, motif, periode, services, geste, reprise,
                suspendues, toutes);
    }
}
