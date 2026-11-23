package ca.vinaitsolution.telesoin.application.charge;

import ca.vinaitsolution.telesoin.domain.charge.ChargeDeLIntervenant;
import ca.vinaitsolution.telesoin.domain.charge.ChargeDuLieu;
import ca.vinaitsolution.telesoin.domain.charge.Heures;
import java.time.LocalDate;
import java.util.List;

/** Ce que les écrans des charges reçoivent (ADR-0045) : des valeurs, jamais un objet du domaine. */
public final class VuesDesCharges {

    private VuesDesCharges() {
    }

    /** Une valeur choisie ou à choisir : équipe, territoire, mode, programme, rôle. */
    public record VueValeur(String id, String libelle) {
    }

    /**
     * Planifié et réalisé, en minutes; taux de réalisation en pour cent, -1 s'il n'y avait rien de planifié; part
     * directe avec l'usager, planifiée et réalisée.
     */
    public record VueHeures(long minutesPlanifiees, long minutesRealisees, long ecartMinutes, long tauxDeRealisation,
                            int activites, long directesPlanifiees, long directesRealisees) {

        static VueHeures de(Heures heures) {
            return new VueHeures(heures.minutesPlanifiees(), heures.minutesRealisees(), heures.ecartEnMinutes(),
                    heures.tauxDeRealisation(), heures.activites(), heures.directesPlanifiees(),
                    heures.directesRealisees());
        }
    }

    /** Un intervenant : membre de l'équipe, ou venu y prêter main-forte. */
    public record VueLigneDeTravail(String intervenant, boolean membre, VueHeures heures) {
    }

    public record VueModeDeTravail(VueValeur mode, VueHeures heures) {
    }

    /**
     * La charge de travail d'une équipe (critère 5.9). Les heures directes avec l'usager sont celles des modes
     * d'intervention que l'établissement marque « direct » à son référentiel (ADR-0045).
     */
    public record VueChargeDeTravail(LocalDate du, LocalDate au, String equipe, String territoire, String mode,
                                     List<VueValeur> equipes, List<VueValeur> territoires, List<VueValeur> modes,
                                     VueHeures deLEquipe, VueHeures nonAssignees, List<VueLigneDeTravail> intervenants,
                                     List<VueModeDeTravail> parMode) {
    }

    /**
     * La charge de cas d'un intervenant (critère 5.10).
     *
     * @param usagers        tous ses usagers, comparés à la cible
     * @param usagersRetenus ceux qui répondent au filtre de territoire ou de programme; tous sans filtre
     * @param provenance     d'où vient la cible : unité, territoire, établissement ou défaut
     */
    public record VueChargeDIntervenant(String intervenant, String unite, long usagers, long usagersRetenus, long cible,
                                        String provenance, long depassement, long placesLibres, long pourcentage) {

        static VueChargeDIntervenant de(ChargeDeLIntervenant charge, String unite, long retenus, String provenance) {
            return new VueChargeDIntervenant(charge.intervenant(), unite, charge.usagers(), retenus, charge.cible(),
                    provenance, charge.depassement(), charge.placesLibres(), charge.pourcentage());
        }
    }

    public record VueChargeDeProgramme(VueValeur programme, long rattaches, long attribues, long sansIntervenant) {

        static VueChargeDeProgramme de(VueValeur programme, ChargeDuLieu charge) {
            return new VueChargeDeProgramme(programme, charge.rattaches(), charge.attribues(), charge.sansIntervenant());
        }
    }

    public record VueChargeDeTerritoire(String code, String libelle, long rattaches, long attribues,
                                        long sansIntervenant, long capacite, boolean capacitePartielle,
                                        long depassement, List<VueChargeDeProgramme> programmes) {

        static VueChargeDeTerritoire de(String libelle, ChargeDuLieu charge, List<VueChargeDeProgramme> programmes) {
            return new VueChargeDeTerritoire(charge.code(), libelle, charge.rattaches(), charge.attribues(),
                    charge.sansIntervenant(), charge.capacite(), charge.capacitePartielle(), charge.depassement(),
                    programmes);
        }
    }

    /** La répartition des cas un jour donné, par intervenant puis par territoire et programme. */
    public record VueChargeDeCas(LocalDate le, String territoire, String programme, List<VueValeur> territoires,
                                 List<VueValeur> programmes, List<VueValeur> roles,
                                 List<VueChargeDIntervenant> intervenants, List<VueChargeDeTerritoire> parTerritoire) {
    }

    /** Une attribution de l'historique d'un usager; la fin est nulle tant qu'elle vaut. */
    public record VueAttribution(String identifiant, String usager, String intervenant, VueValeur role,
                                 boolean exclusif, LocalDate debut, String attribueePar, String attribueeA,
                                 LocalDate fin, String motifDeFin, String termineePar, boolean active) {
    }

    public record VueAttributionsDeLUsager(String usager, String nom, LocalDate le, List<VueValeur> roles,
                                           List<VueAttribution> attributions) {
    }
}
