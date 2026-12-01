package ca.vinaitsolution.telesoin.domain.rapport;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Les faits d'une demande de services que lisent les indicateurs d'attente d'un premier service (addenda 1, Q33;
 * ADR-0175), relus des demandes et de leur historique (critères 2.3 et 2.5, ADR-0029) — aucun fait n'est tenu à part.
 *
 * <p><strong>Définitions retenues, à valider par l'organisme</strong> : l'attente commence à la réception de la
 * demande; le premier service est sa première intervention (le jalon du critère 2.3, constaté du premier service
 * rendu, ADR-0043); une demande close — fermée, refusée, annulée — sans service sort de l'attente à sa clôture.
 *
 * @param programme       le programme-service de la demande, s'il est précisé
 * @param priorite        la priorité de la demande à la date de l'indicateur
 * @param premierServiceA la première intervention, si elle a eu lieu
 * @param closeA          la clôture de la demande, si elle est close
 * @param inscriteEnListe vrai si la demande est inscrite, à la date de l'indicateur, sur la liste d'attente de son
 *                        service (critère 2.5)
 */
public record DemandeEnAttente(UUID demande, IdentifiantUsager usager, IdentifiantEquipe equipe,
                               Regroupement programme, Regroupement service, Regroupement priorite, Instant recueA,
                               Instant premierServiceA, Instant closeA, boolean inscriteEnListe) {

    /** Un programme-service, un service ou une priorité : sa valeur de référentiel et son libellé affiché. */
    public record Regroupement(IdentifiantValeur valeur, String libelle) {

        /** Le regroupement de l'établissement entier : aucune valeur, un libellé vide. */
        public static final Regroupement ETABLISSEMENT = new Regroupement(null, "");

        public Regroupement {
            libelle = libelle == null ? "" : libelle.strip();
        }
    }

    /** Un regroupement d'un niveau donné, auquel la demande appartient. */
    public record Appartenance(NiveauDeRegroupement niveau, Regroupement regroupement) {

        public PorteeDeCible portee() {
            return new PorteeDeCible(niveau, regroupement.valeur());
        }
    }

    public DemandeEnAttente {
        Objects.requireNonNull(demande, "demande");
        if (usager == null || equipe == null || service == null || service.valeur() == null || priorite == null
                || priorite.valeur() == null || recueA == null) {
            throw new RegleMetierViolee("refus.domaine.rapport.demande-en-attente-nomme-son-usager",
                    "Une demande en attente nomme son usager, son équipe, son service, sa priorité et sa réception.");
        }
    }

    /**
     * Vrai si la demande attend son premier service à cet instant : reçue avant, ni servie ni close avant.
     */
    public boolean enAttenteA(Instant date) {
        return recueA.isBefore(date) && (premierServiceA == null || !premierServiceA.isBefore(date))
                && (closeA == null || !closeA.isBefore(date));
    }

    /** Vrai si le premier service a eu lieu dans la période, début compris, fin exclue. */
    public boolean servieEntre(Instant debut, Instant fin) {
        return premierServiceA != null && !premierServiceA.isBefore(debut) && premierServiceA.isBefore(fin);
    }

    /** L'attente en cours à cet instant, depuis la réception. */
    public Duration attenteA(Instant date) {
        return Duration.between(recueA, date);
    }

    /** L'attente écoulée de la réception au premier service, s'il a eu lieu. */
    public Optional<Duration> attenteJusquAuPremierService() {
        return Optional.ofNullable(premierServiceA).map(premier -> Duration.between(recueA, premier));
    }

    /**
     * Les regroupements où la demande compte : l'établissement, son programme-service s'il est précisé, son service et
     * sa priorité.
     */
    public List<Appartenance> appartenances() {
        List<Appartenance> appartenances = new ArrayList<>();
        appartenances.add(new Appartenance(NiveauDeRegroupement.ETABLISSEMENT, Regroupement.ETABLISSEMENT));
        if (programme != null && programme.valeur() != null) {
            appartenances.add(new Appartenance(NiveauDeRegroupement.PROGRAMME, programme));
        }
        appartenances.add(new Appartenance(NiveauDeRegroupement.SERVICE, service));
        appartenances.add(new Appartenance(NiveauDeRegroupement.PRIORITE, priorite));
        return appartenances;
    }

    /** Vrai si la demande compte dans le regroupement de ce niveau qui porte ce libellé. */
    public boolean appartientA(NiveauDeRegroupement niveau, String libelle) {
        return appartenances().stream().anyMatch(appartenance -> appartenance.niveau() == niveau
                && appartenance.regroupement().libelle().equals(libelle));
    }
}
