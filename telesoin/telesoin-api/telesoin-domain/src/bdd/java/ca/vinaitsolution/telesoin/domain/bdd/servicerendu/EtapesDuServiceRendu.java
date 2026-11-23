package ca.vinaitsolution.telesoin.domain.bdd.servicerendu;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.servicerendu.Autorisation;
import ca.vinaitsolution.telesoin.domain.servicerendu.ConstatDuService;
import ca.vinaitsolution.telesoin.domain.servicerendu.Justification;
import ca.vinaitsolution.telesoin.domain.servicerendu.ModeDeConfirmation;
import ca.vinaitsolution.telesoin.domain.servicerendu.NatureDEcart;
import ca.vinaitsolution.telesoin.domain.servicerendu.NatureDeRealisation;
import ca.vinaitsolution.telesoin.domain.servicerendu.OccurrencePrevue;
import ca.vinaitsolution.telesoin.domain.servicerendu.Rapprochement;
import ca.vinaitsolution.telesoin.domain.servicerendu.ServiceFacture;
import ca.vinaitsolution.telesoin.domain.servicerendu.Realisation;
import ca.vinaitsolution.telesoin.domain.servicerendu.RegleDeJustification;
import ca.vinaitsolution.telesoin.domain.servicerendu.ServiceRendu;
import ca.vinaitsolution.telesoin.domain.servicerendu.Signature;
import ca.vinaitsolution.telesoin.domain.servicerendu.Statut;
import ca.vinaitsolution.telesoin.domain.servicerendu.VersionDuServiceRendu;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Étapes de « Service rendu, correction approuvée et rapprochement » (US-422, CE-01 à CE-11), sur le domaine
 * seul. Instants fixes : le domaine reçoit le temps, il ne le lit pas.
 */
public class EtapesDuServiceRendu {

    private static final Instant NEUF_HEURES = Instant.parse("2027-03-01T14:00:00Z");
    private static final Instant APRES = NEUF_HEURES.plus(Duration.ofDays(1));
    private static final IdentifiantValeur SOINS = new IdentifiantValeur(new UUID(1, 1));
    private static final IdentifiantValeur MOTIF = new IdentifiantValeur(new UUID(5, 1));

    private ConstatDuService constat;
    private ServiceRendu service;
    private RuntimeException refus;
    private OccurrencePrevue prevue;
    private List<Autorisation> autorisations = List.of();
    private Optional<ConstatDuService> rendu = Optional.empty();
    private Set<NatureDEcart> ecarts;

    private static Statut statut(String nature) {
        NatureDeRealisation lue = NatureDeRealisation.valueOf(nature);
        return new Statut(new IdentifiantValeur(new UUID(6, lue.ordinal())), lue);
    }

    private static Realisation realisation(int minutes) {
        return new Realisation(new Intervalle(NEUF_HEURES, NEUF_HEURES.plus(Duration.ofMinutes(Math.max(minutes, 50)))),
                Duration.ofMinutes(minutes), "Domicile", Set.of());
    }

    private void tenter(Runnable geste) {
        try {
            geste.run();
        } catch (RuntimeException refuse) {
            refus = refuse;
        }
    }

    private static Signature signature(String auteur) {
        return new Signature(auteur, APRES, ModeDeConfirmation.PAR_L_INTERVENANT, Optional.empty());
    }

    @Quand("un service {string} est constaté de 09:00 à 09:50, {int} minutes, à {string}")
    public void constaterAvecPeriode(String nature, int minutes, String lieu) {
        tenter(() -> constat = new ConstatDuService(statut(nature), SOINS, Optional.of(new Realisation(
                new Intervalle(NEUF_HEURES, NEUF_HEURES.plus(Duration.ofMinutes(50))), Duration.ofMinutes(minutes), lieu,
                Set.of())), Optional.empty()));
    }

    @Quand("un service {string} est constaté sans période")
    public void constaterSansPeriode(String nature) {
        tenter(() -> constat = new ConstatDuService(statut(nature), SOINS, Optional.empty(), Optional.empty()));
    }

    @Alors("le constat est accepté")
    public void constatAccepte() {
        assertThat(refus).isNull();
        assertThat(constat.justification()).isEmpty();
    }

    @Alors("il est refusé avec le message {string}")
    public void refuse(String message) {
        assertThat(refus).isNotNull();
        assertThat(refus.getMessage()).contains(message);
    }

    @Etantdonné("un service {string} constaté sans motif")
    public void constateSansMotif(String nature) {
        constat = new ConstatDuService(statut(nature), SOINS, Optional.empty(), Optional.empty());
    }

    @Quand("la justification est vérifiée selon la règle par défaut")
    public void verifierParDefaut() {
        tenter(() -> RegleDeJustification.parDefaut().exigerJustifie(constat));
    }

    @Quand("la justification est vérifiée selon une règle qui n'exige rien pour {string}")
    public void verifierSansExigence(String nature) {
        Set<NatureDeRealisation> exigees = EnumSet.allOf(NatureDeRealisation.class);
        exigees.remove(NatureDeRealisation.valueOf(nature));
        tenter(() -> new RegleDeJustification(exigees).exigerJustifie(constat));
    }

    @Alors("la justification est acceptée")
    public void justificationAcceptee() {
        assertThat(refus).isNull();
    }

    @Etantdonné("un service confirmé par {string}")
    public void confirme(String auteur) {
        service = ServiceRendu.confirmer(new ServiceRendu.Entete(UUID.randomUUID(), new IdentifiantEtablissement("ESSAI"),
                        UUID.randomUUID(), UUID.randomUUID(), new IdentifiantEquipe(new UUID(2, 1)), Optional.empty()),
                new VersionDuServiceRendu(UUID.randomUUID(), 1, new ConstatDuService(statut("REALISE"), SOINS,
                        Optional.of(realisation(50)), Optional.empty()), signature(auteur), Optional.empty()));
    }

    @Etantdonné("une correction proposée par {string}")
    public void correctionProposee(String auteur) {
        service.proposer(UUID.randomUUID(), new ConstatDuService(statut("NON_REALISE"), SOINS, Optional.empty(),
                Optional.of(new Justification(MOTIF, Optional.empty()))), signature(auteur), "Usager absent");
    }

    @Quand("{string} approuve la correction")
    public void approuver(String par) {
        tenter(() -> service.decider(UUID.randomUUID(), 2, true, par, APRES, null));
    }

    @Quand("{string} refuse la correction sans motif")
    public void refuserSansMotif(String par) {
        tenter(() -> service.decider(UUID.randomUUID(), 2, false, par, APRES, null));
    }

    @Alors("la correction est en vigueur et la confirmation est remplacée")
    public void correctionEnVigueur() {
        assertThat(refus).isNull();
        assertThat(service.enVigueur().numero()).isEqualTo(2);
        assertThat(service.situation(service.version(1))).isEqualTo(ServiceRendu.Situation.REMPLACEE);
    }

    @Etantdonné("une occurrence passée de {int} minutes auprès d'un usager")
    public void occurrencePassee(int minutes) {
        prevue = new OccurrencePrevue(UUID.randomUUID(), UUID.randomUUID(), new IdentifiantEtablissement("ESSAI"),
                new IdentifiantEquipe(new UUID(2, 1)), Optional.of(new IdentifiantUsager(new UUID(3, 1))),
                LocalDate.of(2027, 3, 1), new Intervalle(NEUF_HEURES, NEUF_HEURES.plus(Duration.ofMinutes(minutes))),
                false, Set.of("inf.tremblay"), SOINS, "Domicile", Duration.ofMinutes(minutes), Optional.empty(),
                Optional.empty());
    }

    @Etantdonné("une autorisation accordée")
    public void autorisationAccordee() {
        autorisations = List.of(new Autorisation(true, Optional.of(SOINS)));
    }

    @Etantdonné("aucune autorisation accordée")
    public void aucuneAutorisation() {
        autorisations = List.of(new Autorisation(false, Optional.of(SOINS)));
    }

    @Etantdonné("aucun service confirmé")
    public void aucunService() {
        rendu = Optional.empty();
    }

    @Etantdonné("un service réalisé en {int} minutes")
    public void serviceRealise(int minutes) {
        rendu = Optional.of(new ConstatDuService(statut("REALISE"), SOINS, Optional.of(realisation(minutes)),
                Optional.empty()));
    }

    @Quand("le rapprochement est fait avec une tolérance de {int} minutes")
    public void rapprocher(int minutes) {
        ecarts = Rapprochement.ecarts(prevue, autorisations, rendu, Duration.ofMinutes(minutes), APRES);
    }

    @Alors("les écarts sont {string}")
    public void ecartsSont(String attendus) {
        assertThat(ecarts).isEqualTo(Arrays.stream(attendus.split(",")).map(String::strip).map(NatureDEcart::valueOf)
                .collect(Collectors.toSet()));
    }

    private final List<ServiceFacture> facturees = new java.util.ArrayList<>();

    private ServiceFacture ligne(Optional<IdentifiantUsager> usager, LocalDate jour, List<String> ecartsDeLaLigne) {
        return new ServiceFacture("F-1", "EÉSAD de la Côte", facturees.size() + 1, usager, jour, Optional.of(SOINS),
                "SOINS_INFIRMIERS", ecartsDeLaLigne);
    }

    @Etantdonné("une ligne de facture concordante pour cet usager, ce jour et ce service")
    public void ligneConcordante() {
        facturees.add(ligne(prevue.usager(), prevue.jour(), List.of()));
    }

    @Etantdonné("une ligne de facture en écart {string}")
    public void ligneEnEcart(String ecart) {
        facturees.add(ligne(prevue.usager(), prevue.jour(), List.of(ecart)));
    }

    @Etantdonné("une ligne de facture du lendemain pour cet usager et ce service")
    public void ligneDuLendemain() {
        facturees.add(ligne(prevue.usager(), prevue.jour().plusDays(1), List.of()));
    }

    @Etantdonné("une ligne de facture dont l'usager n'est pas reconnu")
    public void ligneSansUsager() {
        facturees.add(ligne(Optional.empty(), prevue.jour(), List.of()));
    }

    @Quand("le rapprochement est fait avec le facturé")
    public void rapprocherAvecLeFacture() {
        ecarts = java.util.EnumSet.noneOf(NatureDEcart.class);
        ecarts.addAll(Rapprochement.ecarts(prevue, autorisations, rendu, Duration.ofMinutes(15), APRES));
        ecarts.addAll(Rapprochement.facturation(facturees.stream()
                .filter(facturee -> facturee.facture(prevue, SOINS)).toList()));
    }

    @Alors("la ligne facture l'occurrence")
    public void facture() {
        assertThat(facturees.getFirst().facture(prevue, SOINS)).isTrue();
    }

    @Alors("la ligne ne facture pas l'occurrence")
    public void neFacturePas() {
        assertThat(facturees.getFirst().facture(prevue, SOINS)).isFalse();
        assertThat(ecarts).isEmpty();
    }

    @Alors("les écarts sont vides")
    public void aucunEcart() {
        assertThat(ecarts).isEmpty();
    }
}
