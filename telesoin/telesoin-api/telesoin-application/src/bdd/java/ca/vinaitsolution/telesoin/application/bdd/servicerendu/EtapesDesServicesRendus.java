package ca.vinaitsolution.telesoin.application.bdd.servicerendu;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.ReferentielsDEssai;
import ca.vinaitsolution.telesoin.application.doubles.ServicesRendusEnMemoire;
import ca.vinaitsolution.telesoin.application.servicerendu.CommandeConstat;
import ca.vinaitsolution.telesoin.application.servicerendu.ConfirmerLesServicesRendus;
import ca.vinaitsolution.telesoin.application.servicerendu.CorrigerLesServicesRendus;
import ca.vinaitsolution.telesoin.application.servicerendu.SourcesDesServicesRendus;
import ca.vinaitsolution.telesoin.application.servicerendu.VuesDesServicesRendus.VueOccurrence;
import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.organisation.ReferentielsDeLOrganisation;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.servicerendu.Autorisation;
import ca.vinaitsolution.telesoin.domain.servicerendu.ModeDeConfirmation;
import ca.vinaitsolution.telesoin.domain.servicerendu.OccurrencePrevue;
import ca.vinaitsolution.telesoin.domain.servicerendu.ReferentielsDesServicesRendus;
import ca.vinaitsolution.telesoin.domain.servicerendu.ReglesDesServicesRendus;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Étapes de « Confirmer et corriger un service rendu selon ses droits » (US-422, CE-01 à CE-05) et de « Mode de
 * réalisation consigné au service rendu » (US-623, CE-01 à CE-04), sur les cas d'utilisation avec des doublures en mémoire. Aujourd'hui : mardi 2 mars 2027, 10 h à Toronto.
 */
public class EtapesDesServicesRendus {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final ZoneId TORONTO = ZoneId.of("America/Toronto");
    private static final Instant MAINTENANT = Instant.parse("2027-03-02T15:00:00Z");
    private static final LocalDate HIER = LocalDate.of(2027, 3, 1);
    private static final IdentifiantEquipe SAD = new IdentifiantEquipe(new UUID(8, 1));
    private static final Set<String> DE_L_INTERVENANT = Set.of("services-rendus.services.consulter",
            "services-rendus.services.confirmer", "services-rendus.corrections.proposer");
    private static final ContexteAutorisation PILOTE = new ContexteAutorisation("pilote", ICI, Set.of(),
            EnumSet.of(Role.ROLE_TS_PILOTAGE), Set.of("services-rendus.services.consulter",
            "services-rendus.services.saisir", "services-rendus.corrections.proposer",
            "services-rendus.corrections.approuver", "services-rendus.ecarts.consulter"));

    private final ReferentielsDEssai referentiels = new ReferentielsDEssai();
    private final ServicesRendusEnMemoire.Premieres premieres = new ServicesRendusEnMemoire.Premieres();
    private final UUID demande = UUID.randomUUID();
    private ReglesDesServicesRendus regles = ReglesDesServicesRendus.parDefaut();
    private ConfirmerLesServicesRendus confirmer;
    private CorrigerLesServicesRendus corriger;
    private OccurrencePrevue visite;
    private VueOccurrence vue;
    private String service;
    private RuntimeException refus;

    private static ContexteAutorisation intervenante(String identifiant) {
        return new ContexteAutorisation(identifiant, ICI, Set.of(), EnumSet.of(Role.ROLE_TS_INTERVENANT),
                DE_L_INTERVENANT);
    }

    private UUID valeur(String type, String code) {
        return referentiels.valeur(ICI, type, code);
    }

    private CommandeConstat realisee(ModeDeConfirmation mode) {
        return new CommandeConstat(mode, mode.exigeUneProvenance() ? "Feuille de route" : null,
                valeur(ReferentielsDesServicesRendus.STATUT, "REALISE"), null, HIER.atTime(9, 0), HIER.atTime(9, 50),
                null, null, null, null, null);
    }

    private void tenter(Runnable geste) {
        try {
            geste.run();
        } catch (RuntimeException refuse) {
            refus = refuse;
        }
    }

    @Etantdonné("la visite d'hier, issue d'une demande, assignée à {string}")
    public void visiteDHier(String intervenant) {
        DepotsEnMemoire.Organisation organisation = new DepotsEnMemoire.Organisation();
        organisation.enregistrerEquipe(Equipe.constituer(SAD, ICI, "UNITE-1", "Équipe SAD",
                Set.of("inf.a", "inf.b", "pilote")));
        IdentifiantValeur soins = new IdentifiantValeur(valeur(ReferentielsDeLOrganisation.SERVICE_OFFERT,
                "SOINS_INFIRMIERS"));
        ServicesRendusEnMemoire.Occurrences occurrences = new ServicesRendusEnMemoire.Occurrences();
        Instant neufHeures = HIER.atTime(9, 0).atZone(TORONTO).toInstant();
        visite = occurrences.prevoir(new OccurrencePrevue(UUID.randomUUID(), UUID.randomUUID(), ICI, SAD,
                Optional.empty(), HIER, new Intervalle(neufHeures, neufHeures.plus(Duration.ofHours(1))), false,
                Set.of(intervenant), soins, "Domicile", Duration.ofHours(1), Optional.of(demande), Optional.empty()));
        AtomicLong compteur = new AtomicLong();
        SourcesDesServicesRendus sources = new SourcesDesServicesRendus(new ServicesRendusEnMemoire.Services(),
                new SourcesDesServicesRendus.Ailleurs(occurrences, new ServicesRendusEnMemoire.Autorisations()
                        .demande(demande, new Autorisation(true, Optional.of(soins))), premieres, organisation,
                        new DepotsEnMemoire.Usagers(), new ServicesRendusEnMemoire.Mandats()),
                referentiels.consultation(), etablissement -> Clock.fixed(MAINTENANT, TORONTO),
                () -> new UUID(0xB2, compteur.incrementAndGet()), etablissement -> regles);
        confirmer = new ConfirmerLesServicesRendus(sources);
        corriger = new CorrigerLesServicesRendus(sources);
    }

    @Etantdonné("un établissement qui n'offre que la saisie administrative")
    public void saisieAdministrativeSeule() {
        regles = new ReglesDesServicesRendus(Set.of(ModeDeConfirmation.SAISIE_ADMINISTRATIVE), null, null);
    }

    @Quand("{string} confirme la visite {string} par le mécanisme {string}")
    public void confirmerPar(String intervenant, String statut, String mode) {
        tenter(() -> vue = confirmer.confirmer(intervenante(intervenant), visite.identifiant().toString(),
                realisee(ModeDeConfirmation.valueOf(mode))));
    }

    @Etantdonné("{string} a confirmé la visite {string}")
    public void aConfirme(String intervenant, String statut) {
        service = confirmer.confirmer(intervenante(intervenant), visite.identifiant().toString(),
                realisee(ModeDeConfirmation.PAR_L_INTERVENANT)).serviceRendu().identifiant();
    }

    @Etantdonné("{string} propose de la corriger en {string}, l'usager étant absent")
    public void proposer(String intervenant, String statut) {
        corriger.proposer(intervenante(intervenant), service, new CorrigerLesServicesRendus.CommandeCorrection(
                new CommandeConstat(ModeDeConfirmation.PAR_L_INTERVENANT, null,
                        valeur(ReferentielsDesServicesRendus.STATUT, "NON_REALISE"), null, null, null, null, null, null,
                        valeur(ReferentielsDesServicesRendus.MOTIF, "USAGER_ABSENT"), null), "Usager absent"));
    }

    private CommandeConstat enMode(CommandeConstat commande, String mode) {
        return new CommandeConstat(commande.mode(), commande.provenance(), commande.statut(), commande.service(),
                commande.debut(), commande.fin(), commande.dureeMinutes(), commande.lieu(), commande.taches(),
                commande.motif(), commande.precision(), commande.preuve(),
                valeur(ReferentielsDesServicesRendus.MODE_DE_REALISATION, mode));
    }

    @Quand("{string} confirme la visite réalisée en mode {string}")
    public void confirmerEnMode(String intervenant, String mode) {
        tenter(() -> vue = confirmer.confirmer(intervenante(intervenant), visite.identifiant().toString(),
                enMode(realisee(ModeDeConfirmation.PAR_L_INTERVENANT), mode)));
    }

    @Quand("{string} confirme la visite refusée par l'usager en mode {string}")
    public void refuseeEnMode(String intervenant, String mode) {
        tenter(() -> vue = confirmer.confirmer(intervenante(intervenant), visite.identifiant().toString(),
                enMode(new CommandeConstat(ModeDeConfirmation.PAR_L_INTERVENANT, null,
                        valeur(ReferentielsDesServicesRendus.STATUT, "REFUSE"), null, null, null, null, null, null,
                        valeur(ReferentielsDesServicesRendus.MOTIF, "USAGER_ABSENT"), null), mode)));
    }

    @Etantdonné("{string} a confirmé la visite réalisée en mode {string}")
    public void aConfirmeEnMode(String intervenant, String mode) {
        service = confirmer.confirmer(intervenante(intervenant), visite.identifiant().toString(),
                enMode(realisee(ModeDeConfirmation.PAR_L_INTERVENANT), mode)).serviceRendu().identifiant();
    }

    @Etantdonné("{string} propose de corriger le mode en {string}")
    public void corrigerLeMode(String intervenant, String mode) {
        corriger.proposer(intervenante(intervenant), service, new CorrigerLesServicesRendus.CommandeCorrection(
                enMode(realisee(ModeDeConfirmation.PAR_L_INTERVENANT), mode), "Rendu par téléphone en fait"));
    }

    @Alors("le service rendu dit le mode de réalisation {string}")
    public void modeDit(String libelle) {
        assertThat(vue.serviceRendu().versions().getFirst().modeDeRealisation().libelle()).isEqualTo(libelle);
    }

    @Alors("le mode de réalisation du service rendu n'est pas précisé")
    public void modeNonPrecise() {
        assertThat(vue.serviceRendu().versions().getFirst().modeDeRealisation()).isNull();
    }

    @Alors("la correction est en vigueur, en mode {string}")
    public void correctionEnMode(String libelle) {
        assertThat(vue.serviceRendu().versions()).extracting(v -> v.situation())
                .containsExactly("REMPLACEE", "EN_VIGUEUR");
        assertThat(vue.serviceRendu().versions().get(1).modeDeRealisation().libelle()).isEqualTo(libelle);
    }

    @Quand("le pilotage approuve la correction")
    public void approuver() {
        vue = corriger.decider(PILOTE, service, 2, new CorrigerLesServicesRendus.CommandeDecision(true, null));
    }

    @Alors("le service rendu est en vigueur")
    public void enVigueur() {
        assertThat(refus).isNull();
        assertThat(vue.serviceRendu().versions().getFirst().situation()).isEqualTo("EN_VIGUEUR");
    }

    @Alors("la première intervention est signalée à la demande")
    public void premiereIntervention() {
        assertThat(premieres.signalees()).extracting(ServicesRendusEnMemoire.Premieres.Signalee::demande)
                .containsExactly(demande);
    }

    @Alors("la confirmation lui est refusée")
    public void accesRefuse() {
        assertThat(refus).isInstanceOf(AccesRefuse.class);
    }

    @Alors("la confirmation est refusée avec le message {string}")
    public void refusee(String message) {
        assertThat(refus).hasMessageContaining(message);
    }

    @Alors("la correction est en vigueur")
    public void correctionEnVigueur() {
        assertThat(vue.serviceRendu().versions()).extracting(v -> v.situation())
                .containsExactly("REMPLACEE", "EN_VIGUEUR");
        assertThat(List.of(vue.serviceRendu().versions().get(1).nature())).containsExactly("NON_REALISE");
    }
}
