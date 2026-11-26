package ca.vinaitsolution.telesoin.application.bdd.servicerendu;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.ReferentielsDEssai;
import ca.vinaitsolution.telesoin.application.doubles.ServicesRendusEnMemoire;
import ca.vinaitsolution.telesoin.application.servicerendu.RattacherLesServicesDeclares;
import ca.vinaitsolution.telesoin.application.servicerendu.SourcesDesServicesRendus;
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
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.servicerendu.NatureDeRealisation;
import ca.vinaitsolution.telesoin.domain.servicerendu.OccurrencePrevue;
import ca.vinaitsolution.telesoin.domain.servicerendu.ReglesDesServicesRendus;
import ca.vinaitsolution.telesoin.domain.servicerendu.ServiceRendu;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

/** Étapes du rattachement d'un service déclaré reconnu au service rendu de son occurrence (US-519, 8.5, ADR-0135). */
public class EtapesDesServicesDeclaresRattaches {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final ZoneId TORONTO = ZoneId.of("America/Toronto");
    private static final Instant MAINTENANT = Instant.parse("2027-03-02T15:00:00Z");
    private static final LocalDate HIER = LocalDate.of(2027, 3, 1);
    private static final IdentifiantEquipe SAD = new IdentifiantEquipe(new UUID(8, 1));
    private static final IdentifiantUsager LOUISE = new IdentifiantUsager(new UUID(3, 1));
    private static final UUID DEMANDE = new UUID(2, 1);

    private final ContexteAutorisation pilote = new ContexteAutorisation("pilote", ICI, Set.of(SAD),
            EnumSet.of(Role.ROLE_TS_PILOTAGE));
    private final ReferentielsDEssai referentiels = new ReferentielsDEssai();
    private final ServicesRendusEnMemoire.Services services = new ServicesRendusEnMemoire.Services();
    private final ServicesRendusEnMemoire.Occurrences occurrences = new ServicesRendusEnMemoire.Occurrences();
    private final DepotsEnMemoire.Journal journal = new DepotsEnMemoire.Journal();
    private final AtomicLong compteur = new AtomicLong();
    private final RattacherLesServicesDeclares rattacher = new RattacherLesServicesDeclares(
            new SourcesDesServicesRendus(services, new SourcesDesServicesRendus.Ailleurs(occurrences,
                    new ServicesRendusEnMemoire.Autorisations(), new ServicesRendusEnMemoire.Premieres(),
                    new DepotsEnMemoire.Organisation(), new DepotsEnMemoire.Usagers(),
                    new ServicesRendusEnMemoire.Mandats()),
                    referentiels.consultation(), etablissement -> Clock.fixed(MAINTENANT, TORONTO),
                    () -> new UUID(0xB5, compteur.incrementAndGet()),
                    etablissement -> ReglesDesServicesRendus.parDefaut()), journal);
    private Mandat mandat;
    private ServiceDeclareParLePartenaire reconnu;
    private OccurrencePrevue occurrence;

    @Etantdonné("un mandat confié pour Louise et un service de 45 minutes déclaré hier par le partenaire")
    public void mandatEtDeclaration() {
        mandat = new Mandat(new UUID(4, 1), ICI, new UUID(4, 2), new UUID(4, 3), new UUID(4, 4), DEMANDE, LOUISE, SAD,
                service(), "pilote", Instant.parse("2027-02-01T00:00:00Z"), Optional.empty());
        reconnu = new ServiceDeclareParLePartenaire(new UUID(9, 1), ICI, mandat.identifiant(), mandat.partenaire(),
                LOUISE, new ServiceDeclareParLePartenaire.Prestation(HIER, 45, "Aide au bain"), "julie",
                MAINTENANT.minusSeconds(3600), Optional.empty())
                .decider(new ServiceDeclareParLePartenaire.Decision(true, null, "pilote", MAINTENANT));
    }

    @Etantdonné("une occurrence planifiée hier à 9 h pour Louise sur la demande du mandat")
    public void occurrence() {
        Instant debut = HIER.atTime(9, 0).atZone(TORONTO).toInstant();
        occurrence = occurrences.prevoir(new OccurrencePrevue(UUID.randomUUID(), UUID.randomUUID(), ICI, SAD,
                Optional.of(LOUISE), HIER, new Intervalle(debut, debut.plus(Duration.ofHours(1))), false,
                Set.of("inf.a"), service(), "Domicile", Duration.ofHours(1), Optional.of(DEMANDE), Optional.empty()));
    }

    @Quand("l'équipe rattache le service reconnu")
    public void rattacher() {
        rattacher.rattacher(pilote, mandat, reconnu);
    }

    @Alors("l'occurrence a un service rendu réalisé de {int} minutes, saisi par {string}")
    public void serviceRendu(int minutes, String auteur) {
        ServiceRendu service = services.deLOccurrence(pilote, occurrence.identifiant()).orElseThrow();
        assertThat(service.enVigueur().constat().nature()).isEqualTo(NatureDeRealisation.REALISE);
        assertThat(service.enVigueur().constat().realisation().orElseThrow().duree())
                .isEqualTo(Duration.ofMinutes(minutes));
        assertThat(service.enVigueur().signature().auteur()).isEqualTo(auteur);
    }

    @Alors("le journal compte {int} rattachement de service déclaré pour Louise")
    public void journalise(int nombre) {
        assertThat(journal.contenu.stream().filter(entree -> entree.acte() == ActeJournalise.RATTACHER_UN_SERVICE_DECLARE
                && LOUISE.equals(entree.usagerConcerne()))).hasSize(nombre);
    }

    @Alors("aucun service rendu n'est créé")
    public void aucun() {
        assertThat(services.deLUsager(pilote, LOUISE)).isEmpty();
        assertThat(journal.contenu).isEmpty();
    }

    private IdentifiantValeur service() {
        return new IdentifiantValeur(referentiels.valeur(ICI, ReferentielsDeLOrganisation.SERVICE_OFFERT,
                "SOINS_INFIRMIERS"));
    }
}
