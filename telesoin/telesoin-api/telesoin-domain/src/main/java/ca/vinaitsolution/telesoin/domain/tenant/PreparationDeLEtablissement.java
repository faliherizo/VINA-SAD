package ca.vinaitsolution.telesoin.domain.tenant;

import java.util.List;
import java.util.Objects;

/**
 * Où en est la préparation d'un établissement (DYN-SA-01 à DYN-SA-05, US-550, ADR-0148) : ce que l'exploitation doit
 * avoir fait avant d'ouvrir les sessions, et ce qu'elle devrait avoir fait.
 *
 * <p><strong>Requis</strong> : le contrat (sans lui, ni plafond de licences ni région d'hébergement), un
 * administrateur actif (sans lui, personne ne peut paramétrer l'établissement) et au moins un contact de l'organisme
 * (sans lui, personne à prévenir d'un incident ou de la fin du contrat). <strong>Recommandés</strong> : des modules
 * au-delà du socle, et le fournisseur d'identités de l'organisme (critère 18.1 : les comptes locaux ne sont pas le
 * mode normal d'authentification).
 *
 * <p>La liste se lit; elle ne bloque pas la mise en service (ADR-0148, option écartée) : c'est l'exploitation qui
 * décide, et l'écran lui dit ce qui manque.
 */
public record PreparationDeLEtablissement(EtatDuTenant etat, List<PointDePreparation> points) {

    public static final String CONTRAT = "contrat";
    public static final String ADMINISTRATEUR = "administrateur";
    public static final String CONTACTS = "contacts";
    public static final String MODULES = "modules";
    public static final String FEDERATION = "federation";

    public PreparationDeLEtablissement {
        Objects.requireNonNull(etat, "La préparation est celle d'un établissement dans un état connu.");
        points = List.copyOf(points);
    }

    /** Ce que l'exploitation a constaté de l'établissement, point par point. */
    public record Constats(boolean contratSaisi, boolean administrateurActif, boolean contactsDeclares,
                           boolean modulesChoisis, boolean federationActive) {
    }

    /** Un point de la liste : sa clé, s'il est requis, et s'il est fait. */
    public record PointDePreparation(String cle, boolean requis, boolean fait) {
    }

    public static PreparationDeLEtablissement evaluer(EtatDuTenant etat, Constats constats) {
        return new PreparationDeLEtablissement(etat, List.of(
                new PointDePreparation(CONTRAT, true, constats.contratSaisi()),
                new PointDePreparation(ADMINISTRATEUR, true, constats.administrateurActif()),
                new PointDePreparation(CONTACTS, true, constats.contactsDeclares()),
                new PointDePreparation(MODULES, false, constats.modulesChoisis()),
                new PointDePreparation(FEDERATION, false, constats.federationActive())));
    }

    /** Tous les points requis sont faits. */
    public boolean estPrete() {
        return points.stream().filter(PointDePreparation::requis).allMatch(PointDePreparation::fait);
    }

    /** Clés des points requis qui ne sont pas faits, dans l'ordre de la liste. */
    public List<String> manquants() {
        return points.stream().filter(point -> point.requis() && !point.fait()).map(PointDePreparation::cle).toList();
    }

    /** Seul un établissement en préparation attend sa mise en service. */
    public boolean attendLaMiseEnService() {
        return etat == EtatDuTenant.EN_PREPARATION;
    }
}
