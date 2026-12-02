package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.travaux.AviserLesEtablissements;
import ca.vinaitsolution.telesoin.application.travaux.ConsulterLesExclusionsDeDisponibilite;
import ca.vinaitsolution.telesoin.application.travaux.ConsulterLesTravauxAnnonces;
import ca.vinaitsolution.telesoin.application.travaux.PlanifierLesTravaux;
import ca.vinaitsolution.telesoin.application.travaux.VueFenetreDeTravaux;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.tenant.ContactsDeLEtablissement;
import ca.vinaitsolution.telesoin.domain.tenant.DepotContacts;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import ca.vinaitsolution.telesoin.domain.travaux.AvisDeTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.CalendrierOuvrable;
import ca.vinaitsolution.telesoin.domain.travaux.CourrierDesTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.DepotFenetresDeTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.EnvironnementDesTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.EtatDeLaFenetre;
import ca.vinaitsolution.telesoin.domain.travaux.FenetreDeTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.MessageDeTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.PolitiqueDesTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.RegistreDesAvisDeTravaux;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

/**
 * US-586 (ADR-0187) — les points d'entrée des travaux planifiés transmettent la requête aux cas d'utilisation, au
 * contexte de la requête. Les refus, la trace au journal et le cloisonnement sont éprouvés sur PostgreSQL
 * ({@code TravauxPlanifiesSurPostgresTest}) et par les scénarios des points d'entrée.
 */
@DisplayName("Points d'entrée des travaux planifiés et du bandeau (US-586)")
class TravauxPlanifiesControllersTest {

    private static final Instant MAINTENANT = Instant.parse("2027-01-04T15:00:00Z");
    private static final IdentifiantEtablissement CAPITALE = IdentifiantEtablissement.capitaleNationale();

    private static final FournisseurContexte CONTEXTE = new FournisseurContexte(null) {
        @Override
        public ContexteAutorisation depuis(HttpServletRequest requete) {
            return new ContexteAutorisation("exploitation.a", CAPITALE, Set.of(),
                    EnumSet.of(Role.ROLE_TS_SUPER_ADMIN));
        }
    };

    private static final class Fenetres implements DepotFenetresDeTravaux {
        private final Map<UUID, FenetreDeTravaux> fenetres = new LinkedHashMap<>();

        @Override
        public List<FenetreDeTravaux> toutes() {
            return List.copyOf(fenetres.values());
        }

        @Override
        public Optional<FenetreDeTravaux> parIdentifiant(UUID identifiant) {
            return Optional.ofNullable(fenetres.get(identifiant));
        }

        @Override
        public void enregistrer(FenetreDeTravaux fenetre) {
            fenetres.put(fenetre.identifiant(), fenetre);
        }
    }

    private static final class Avis implements RegistreDesAvisDeTravaux {
        private final List<AvisDeTravaux> consignes = new ArrayList<>();

        @Override
        public void consigner(List<AvisDeTravaux> avis) {
            consignes.addAll(avis);
        }

        @Override
        public List<AvisDeTravaux> de(UUID fenetre) {
            return consignes.stream().filter(un -> un.fenetre().equals(fenetre)).toList();
        }
    }

    private static final DepotEtablissements REGISTRE = new DepotEtablissements() {
        @Override
        public List<Etablissement> tous() {
            return List.of(Etablissement.inscrire(CAPITALE, "Capitale-Nationale", "exploitant", MAINTENANT));
        }

        @Override
        public Optional<Etablissement> parIdentifiant(IdentifiantEtablissement identifiant) {
            return tous().stream().filter(etablissement -> etablissement.identifiant().equals(identifiant)).findFirst();
        }

        @Override
        public void enregistrer(Etablissement etablissement) {
            throw new UnsupportedOperationException();
        }
    };

    private static final DepotContacts AUCUN_CONTACT = new DepotContacts() {
        @Override
        public ContactsDeLEtablissement de(IdentifiantEtablissement etablissement) {
            return ContactsDeLEtablissement.aucun(etablissement);
        }

        @Override
        public void enregistrer(ContactsDeLEtablissement contacts) {
            throw new UnsupportedOperationException();
        }
    };

    private static final CourrierDesTravaux SANS_RELAIS = new CourrierDesTravaux() {
        @Override
        public boolean estDisponible() {
            return false;
        }

        @Override
        public boolean envoyer(MessageDeTravaux message) {
            throw new UnsupportedOperationException();
        }
    };

    @Test
    @DisplayName("planifier, lister, annuler, lire les exclusions du mois et le bandeau")
    void parcours() {
        Fenetres fenetres = new Fenetres();
        Avis avis = new Avis();
        Clock horloge = Clock.fixed(MAINTENANT, ZoneOffset.UTC);
        PolitiqueDesTravaux politique = new PolitiqueDesTravaux(new CalendrierOuvrable(ZoneId.of("America/Toronto"),
                Set.of()));
        PlanifierLesTravaux planifier = new PlanifierLesTravaux(new PlanifierLesTravaux.Regles(fenetres, REGISTRE,
                politique, avis), new AviserLesEtablissements(new AviserLesEtablissements.Sources(REGISTRE,
                AUCUN_CONTACT), SANS_RELAIS, avis, horloge), horloge, UUID::randomUUID);
        TravauxPlanifiesController controleur = new TravauxPlanifiesController(planifier,
                new ConsulterLesExclusionsDeDisponibilite(fenetres, politique), CONTEXTE);
        MockHttpServletRequest requete = new MockHttpServletRequest();

        VueFenetreDeTravaux vue = controleur.planifier(requete, new TravauxPlanifiesController.DemandeDeFenetre(
                EnvironnementDesTravaux.PRODUCTION, Instant.parse("2027-02-17T06:00:00Z"),
                Instant.parse("2027-02-17T08:00:00Z"), false, Set.of("SQ-CN"), "Mise à niveau", null, false, true));
        assertThat(vue.etablissements()).containsExactly("SQ-CN");
        assertThat(vue.avis().etablissementsSansContact()).containsExactly("SQ-CN");
        assertThat(controleur.lister(requete).fenetres()).containsExactly(vue);
        assertThat(controleur.exclusions(requete, EnvironnementDesTravaux.PRODUCTION, YearMonth.parse("2027-02"))
                .minutesExclues()).isEqualTo(120);

        ConsulterLesTravauxAnnonces annonces = new ConsulterLesTravauxAnnonces(fenetres,
                EnvironnementDesTravaux.PRODUCTION, Clock.fixed(Instant.parse("2027-02-10T00:00:00Z"),
                ZoneOffset.UTC));
        assertThat(new TravauxAnnoncesController(annonces, CONTEXTE).consulter(requete)).hasSize(1);

        assertThat(controleur.annuler(requete, vue.identifiant()).etat()).isEqualTo(EtatDeLaFenetre.ANNULEE);
    }
}
