package ca.vinaitsolution.telesoin.domain.donnees;

import ca.vinaitsolution.telesoin.domain.journal.Empreinte;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

/**
 * Extraction de fin de contrat d'un établissement (FONC-S05, Contrat 10.05 et 10.06).
 *
 * <p>Contrat 10.06 : « À l'expiration du Contrat, le FOURNISSEUR doit procéder à l'extraction des
 * données et les remettre à l'ORGANISME PUBLIC dans un délai de TRENTE (30) jours suivant la date
 * d'expiration du Contrat ». La fin de contrat rend cette obligation suivie : l'échéance est fixée à
 * l'engagement de la clôture, la remise du paquet est consignée, l'organisme en accuse réception.
 *
 * <p>Trois faits, inscrits chacun une fois et dans cet ordre : on ne remet pas avant d'avoir engagé,
 * on n'accuse pas réception de ce qui n'a pas été remis.
 *
 * <p>Les dates se lisent dans le fuseau de l'horloge reçue, celui de l'établissement (DYN-05).
 */
public record FinDeContrat(IdentifiantEtablissement etablissement, EngagementDeFinDeContrat engagement,
                           Optional<RemiseDeFinDeContrat> remise, Optional<AccuseDeReception> accuse) {

    /** Contrat 10.06 : trente jours suivant la date d'expiration du contrat. */
    public static final int DELAI_D_EXTRACTION_EN_JOURS = 30;

    public FinDeContrat {
        if (etablissement == null || engagement == null) {
            throw new RegleMetierViolee("refus.domaine.donnees.fin-contrat-porte-etablissement-engagement",
                    "Une fin de contrat porte son établissement et son engagement.");
        }
        remise = remise == null ? Optional.empty() : remise;
        accuse = accuse == null ? Optional.empty() : accuse;
        if (accuse.isPresent() && remise.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.donnees.accuse-reception-suit-remise",
                    "Un accusé de réception suit une remise.");
        }
    }

    /**
     * Engage la fin de contrat et en fixe l'échéance.
     *
     * <p>Le délai court de l'expiration du contrat. Si le contrat consigné a expiré avant que la
     * clôture ne soit engagée, c'est sa date qui compte — l'engager tard ne prolonge pas le délai
     * dû à l'organisme. Sinon (résiliation avant terme, ou aucun contrat consigné), la fin du contrat
     * est l'engagement lui-même.
     *
     * @param finDuContrat fin effective du contrat consigné, options exercées comprises
     */
    public static FinDeContrat engager(IdentifiantEtablissement etablissement, String par,
                                       Optional<LocalDate> finDuContrat, Clock horloge) {
        LocalDate aujourdhui = LocalDate.now(horloge);
        LocalDate expiration = finDuContrat.filter(fin -> fin.isBefore(aujourdhui)).orElse(aujourdhui);
        return new FinDeContrat(etablissement, new EngagementDeFinDeContrat(horloge.instant(), par, expiration,
                expiration.plusDays(DELAI_D_EXTRACTION_EN_JOURS)), Optional.empty(), Optional.empty());
    }

    /** Un paquet de fin de contrat se produit tant qu'aucun n'a été remis. */
    public void exigerQueLaRemiseResteAFaire() {
        if (estRemise()) {
            throw new RegleMetierViolee("refus.domaine.donnees.paquet-fin-contrat-deja-remis-organisme-remise",
                    "Le paquet de fin de contrat est déjà remis à l'organisme : "
                    + "la remise se consigne une fois.");
        }
    }

    /**
     * Consigne la remise d'un paquet à l'organisme.
     *
     * <p>Le paquet doit avoir été produit depuis l'engagement : avant, les sessions étaient ouvertes et
     * des données ont pu s'écrire après lui — il ne serait pas l'état final que le contrat fait remettre.
     */
    public FinDeContrat remettre(PaquetDeDonnees paquet, String moyen, String par, Instant a) {
        exigerQueLaRemiseResteAFaire();
        if (!paquet.entete().etablissement().equals(etablissement)) {
            throw new RegleMetierViolee("refus.domaine.donnees.paquet-emporte-donnees-autre-etablissement",
                    "Ce paquet emporte les données d'un autre établissement.");
        }
        if (paquet.entete().produitA().isBefore(engagement.engageeA())) {
            throw new RegleMetierViolee("refus.domaine.donnees.paquet-precede-engagement-cloture-donnees-ont-pu",
                    "Ce paquet précède l'engagement de la clôture : des données ont pu "
                    + "s'écrire après lui. Produisez le paquet de fin de contrat, puis consignez sa remise.");
        }
        RemiseDeFinDeContrat faite = new RemiseDeFinDeContrat(paquet.entete().identifiant(),
                paquet.contenu().empreinte(), a, par, moyen);
        return new FinDeContrat(etablissement, engagement, Optional.of(faite), accuse);
    }

    /**
     * Accuse réception au nom de l'organisme.
     *
     * <p>L'empreinte recalculée sur l'archive reçue tient lieu de preuve : seul qui détient le paquet
     * remis peut la produire, et elle atteste du même coup que rien n'a été altéré en chemin.
     */
    public FinDeContrat accuser(Empreinte recalculee, String signataire, String fonction, Instant a) {
        boolean attendu = remise.isPresent() && accuse.isEmpty()
                && remise.get().empreinte().equals(recalculee);
        if (!attendu) {
            throw new AccuseDeReceptionRefuse();
        }
        return new FinDeContrat(etablissement, engagement, remise,
                Optional.of(new AccuseDeReception(a, signataire, fonction)));
    }

    /** La clôture définitive est refusée tant que le paquet n'a pas été remis (Contrat 10.06). */
    public void exigerLaRemise() {
        if (!estRemise()) {
            throw new RemiseDeFinDeContratManquante();
        }
    }

    public boolean estRemise() {
        return remise.isPresent();
    }

    public SituationDeLExtraction situation(Clock horloge) {
        LocalDate echeance = engagement.echeance();
        if (remise.isPresent()) {
            LocalDate remiseLe = LocalDate.ofInstant(remise.get().remiseA(), horloge.getZone());
            return remiseLe.isAfter(echeance)
                    ? SituationDeLExtraction.REMISE_EN_RETARD : SituationDeLExtraction.REMISE_DANS_LE_DELAI;
        }
        return LocalDate.now(horloge).isAfter(echeance)
                ? SituationDeLExtraction.ECHEANCE_DEPASSEE : SituationDeLExtraction.EN_COURS;
    }

    /** Jours jusqu'à l'échéance : zéro le jour même, négatif une fois le délai dépassé. */
    public long joursRestants(Clock horloge) {
        return ChronoUnit.DAYS.between(LocalDate.now(horloge), engagement.echeance());
    }
}
