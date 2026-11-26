package ca.vinaitsolution.telesoin.application.servicerendu;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.ReferentielsDEssai;
import ca.vinaitsolution.telesoin.application.doubles.ServicesRendusEnMemoire;
import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.organisation.ReferentielsDeLOrganisation;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.partenaire.Mandat;
import ca.vinaitsolution.telesoin.domain.partenaire.ServiceDeclareParLePartenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.ServicesRendusDesServicesDeclares.Rattachement;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.servicerendu.ModeDeConfirmation;
import ca.vinaitsolution.telesoin.domain.servicerendu.NatureDeRealisation;
import ca.vinaitsolution.telesoin.domain.servicerendu.OccurrencePrevue;
import ca.vinaitsolution.telesoin.domain.servicerendu.ReferentielsDesServicesRendus;
import ca.vinaitsolution.telesoin.domain.servicerendu.ReglesDesServicesRendus;
import ca.vinaitsolution.telesoin.domain.servicerendu.ServiceRendu;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Critère 8.5 (ADR-0135) : un service déclaré par le partenaire et reconnu par l'équipe devient le service rendu de
 * l'occurrence planifiée qu'il concerne. Aujourd'hui : mardi 2 mars 2027, 10 h à Toronto; le service déclaré a été
 * rendu hier, 45 minutes.
 */
@DisplayName("Rattachement d'un service déclaré reconnu au service rendu de son occurrence (8.5, ADR-0135)")
class RattacherLesServicesDeclaresTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final ZoneId TORONTO = ZoneId.of("America/Toronto");
    private static final Instant MAINTENANT = Instant.parse("2027-03-02T15:00:00Z");
    private static final LocalDate HIER = LocalDate.of(2027, 3, 1);
    private static final IdentifiantEquipe SAD = new IdentifiantEquipe(new UUID(8, 1));
    private static final IdentifiantUsager LOUISE = new IdentifiantUsager(new UUID(3, 1));
    private static final UUID DEMANDE = new UUID(2, 1);

    private final ContexteAutorisation pilote = new ContexteAutorisation("pilote", ICI, Set.of(SAD),
            EnumSet.of(Role.ROLE_TS_PILOTAGE));

    private ReferentielsDEssai referentiels;
    private ServicesRendusEnMemoire.Services services;
    private ServicesRendusEnMemoire.Occurrences occurrences;
    private ServicesRendusEnMemoire.Premieres premieres;
    private DepotsEnMemoire.Journal journal;
    private RattacherLesServicesDeclares rattacher;
    private Mandat mandat;
    private ServiceDeclareParLePartenaire reconnu;

    @BeforeEach
    void preparer() {
        referentiels = new ReferentielsDEssai();
        services = new ServicesRendusEnMemoire.Services();
        occurrences = new ServicesRendusEnMemoire.Occurrences();
        premieres = new ServicesRendusEnMemoire.Premieres();
        journal = new DepotsEnMemoire.Journal();
        AtomicLong compteur = new AtomicLong();
        SourcesDesServicesRendus sources = new SourcesDesServicesRendus(services,
                new SourcesDesServicesRendus.Ailleurs(occurrences, new ServicesRendusEnMemoire.Autorisations(),
                        premieres, new DepotsEnMemoire.Organisation(), new DepotsEnMemoire.Usagers(),
                        new ServicesRendusEnMemoire.Mandats()),
                referentiels.consultation(), etablissement -> Clock.fixed(MAINTENANT, TORONTO),
                () -> new UUID(0xC7, compteur.incrementAndGet()), etablissement -> ReglesDesServicesRendus.parDefaut());
        rattacher = new RattacherLesServicesDeclares(sources, journal);
        mandat = new Mandat(new UUID(4, 1), ICI, new UUID(4, 2), new UUID(4, 3), new UUID(4, 4), DEMANDE, LOUISE, SAD,
                service(), "pilote", Instant.parse("2027-02-01T00:00:00Z"), Optional.empty());
        reconnu = new ServiceDeclareParLePartenaire(new UUID(9, 1), ICI, mandat.identifiant(), mandat.partenaire(),
                LOUISE, new ServiceDeclareParLePartenaire.Prestation(HIER, 45, "Aide au bain"), "julie",
                MAINTENANT.minusSeconds(3600), Optional.empty())
                .decider(new ServiceDeclareParLePartenaire.Decision(true, null, "pilote", MAINTENANT));
    }

    private IdentifiantValeur service() {
        return new IdentifiantValeur(referentiels.valeur(ICI, ReferentielsDeLOrganisation.SERVICE_OFFERT,
                "SOINS_INFIRMIERS"));
    }

    private OccurrencePrevue prevoir(LocalDateTime debut) {
        Instant depart = debut.atZone(TORONTO).toInstant();
        return occurrences.prevoir(new OccurrencePrevue(UUID.randomUUID(), UUID.randomUUID(), ICI, SAD,
                Optional.of(LOUISE), debut.toLocalDate(), new Intervalle(depart, depart.plus(Duration.ofHours(1))),
                false, Set.of("inf.a"), service(), "Domicile", Duration.ofHours(1), Optional.of(DEMANDE),
                Optional.empty()));
    }

    @Test
    @DisplayName("l'occurrence du jour reçoit un service rendu réalisé, saisi par la personne qui l'a reconnu; "
            + "le rattachement est journalisé et la première intervention constatée")
    void rattache() {
        OccurrencePrevue visite = prevoir(HIER.atTime(9, 0));

        Optional<Rattachement> rattachement = rattacher.rattacher(pilote, mandat, reconnu);

        assertThat(rattachement).isPresent();
        assertThat(rattachement.get().occurrence()).isEqualTo(visite.identifiant());
        ServiceRendu service = services.deLOccurrence(pilote, visite.identifiant()).orElseThrow();
        assertThat(service.identifiant()).isEqualTo(rattachement.get().serviceRendu());
        assertThat(service.enVigueur().constat().nature()).isEqualTo(NatureDeRealisation.REALISE);
        assertThat(service.enVigueur().constat().realisation().orElseThrow().duree())
                .isEqualTo(Duration.ofMinutes(45));
        assertThat(service.enVigueur().signature().mode()).isEqualTo(ModeDeConfirmation.SAISIE_ADMINISTRATIVE);
        assertThat(service.enVigueur().signature().auteur()).isEqualTo("pilote");
        assertThat(premieres.signalees()).singleElement()
                .satisfies(signalee -> assertThat(signalee.demande()).isEqualTo(DEMANDE));
        assertThat(journal.contenu).singleElement().satisfies(entree -> {
            assertThat(entree.acte()).isEqualTo(ActeJournalise.RATTACHER_UN_SERVICE_DECLARE);
            assertThat(entree.usagerConcerne()).isEqualTo(LOUISE);
            assertThat(entree.auteur()).isEqualTo("pilote");
            assertThat(entree.precision()).contains(reconnu.identifiant().toString(),
                    visite.identifiant().toString());
        });
    }

    @Test
    @DisplayName("idempotent : l'occurrence qui a déjà son service rendu n'en reçoit pas un second")
    void pasDeSecondService() {
        prevoir(HIER.atTime(9, 0));
        assertThat(rattacher.rattacher(pilote, mandat, reconnu)).isPresent();

        assertThat(rattacher.rattacher(pilote, mandat, reconnu)).isEmpty();
        assertThat(journal.contenu).hasSize(1);
    }

    @Test
    @DisplayName("sans occurrence ce jour-là, rien n'est créé : le service reste une déclaration")
    void sansOccurrence() {
        prevoir(HIER.minusDays(1).atTime(9, 0));

        assertThat(rattacher.rattacher(pilote, mandat, reconnu)).isEmpty();
        assertThat(journal.contenu).isEmpty();
    }

    @Test
    @DisplayName("sans statut actif de nature « réalisé » au référentiel, rien n'est créé")
    void sansStatutRealise() {
        OccurrencePrevue visite = prevoir(HIER.atTime(9, 0));
        referentiels.desactiver(ICI, ReferentielsDesServicesRendus.STATUT,
                referentiels.valeur(ICI, ReferentielsDesServicesRendus.STATUT, "REALISE"));

        assertThat(rattacher.rattacher(pilote, mandat, reconnu)).isEmpty();
        assertThat(services.deLOccurrence(pilote, visite.identifiant())).isEmpty();
    }
}
