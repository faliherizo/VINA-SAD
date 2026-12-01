package ca.vinaitsolution.telesoin.application.usager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.groups.Tuple.tuple;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.FicheUsagerEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.ReferentielsDEssai;
import ca.vinaitsolution.telesoin.application.usager.GererLesHeuresAutorisees.CommandeAutorisation;
import ca.vinaitsolution.telesoin.application.usager.GererLesHeuresAutorisees.VueAutorisation;
import ca.vinaitsolution.telesoin.application.usager.GererLesHeuresAutorisees.VueHeuresAutorisees;
import ca.vinaitsolution.telesoin.domain.organisation.ReferentielsDeLOrganisation;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.usager.HistoriqueDesAutorisationsDHeures.Etat;
import ca.vinaitsolution.telesoin.domain.usager.Periodicite;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Addenda 1, Q27 et Q37 (ADR-0174) — les heures autorisées en allocation directe (CES/AAD) au dossier, par période et
 * pour un service, selon une décision; remplacées plutôt que réécrites; sous les droits de la fiche.
 */
@DisplayName("Heures autorisées CES/AAD au dossier (addenda 1, Q27; ADR-0174)")
class HeuresAutoriseesApplicationTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantEtablissement VOISIN = IdentifiantEtablissement.abitibiTemiscamingue();
    private static final Instant MAINTENANT = Instant.parse("2026-11-15T17:00:00Z");
    private static final LocalDate AUJOURDHUI = LocalDate.of(2026, 11, 15);
    private static final CalendrierDesEtablissements CALENDRIER = etablissement -> Clock.fixed(MAINTENANT,
            ZoneOffset.UTC);

    private FicheUsagerEnMemoire.HeuresAutorisees autorisations;
    private ReferentielsDEssai referentiels;
    private GererLesHeuresAutorisees gerer;
    private IdentifiantUsager louise;

    @BeforeEach
    void preparer() {
        DepotsEnMemoire.Usagers usagers = new DepotsEnMemoire.Usagers();
        autorisations = new FicheUsagerEnMemoire.HeuresAutorisees();
        referentiels = new ReferentielsDEssai();
        AtomicLong compteur = new AtomicLong();
        gerer = new GererLesHeuresAutorisees(new GererLesHeuresAutorisees.Sources(usagers, autorisations,
                referentiels.consultation()), CALENDRIER, () -> new UUID(0x559, compteur.incrementAndGet()));
        Usager usager = Usager.inscrire(ICI, new Usager.Identite(new NumeroAssuranceMaladie("TREL48031212"),
                "Tremblay", "Louise", LocalDate.of(1948, 3, 12), "418-555-0100", null), SourceUsager.SAISIE_MANUELLE,
                MAINTENANT, "agent");
        usagers.enregistrer(usager);
        louise = usager.identifiant();
    }

    private static ContexteAutorisation en(Role role) {
        return new ContexteAutorisation("inf.tremblay", ICI, Set.of(), Set.of(role));
    }

    private UUID service(String code) {
        return referentiels.valeur(ICI, ReferentielsDeLOrganisation.SERVICE_OFFERT, code);
    }

    private static CommandeAutorisation commande(String heures, UUID service, LocalDate du, LocalDate au,
                                                 UUID remplace) {
        return new CommandeAutorisation(new BigDecimal(heures), Periodicite.SEMAINE, service, " Aide au bain ", du, au,
                LocalDate.of(2026, 10, 28), " D-2026-118 ", remplace);
    }

    private VueHeuresAutorisees autoriser(CommandeAutorisation commande) {
        return gerer.autoriser(en(Role.ROLE_TS_INTERVENANT), louise, commande);
    }

    @Nested
    @DisplayName("Au dossier")
    class AuDossier {

        @Test
        @DisplayName("sans autorisation, aucune heure n'est inventée")
        void vierge() {
            VueHeuresAutorisees vue = gerer.consulter(en(Role.ROLE_TS_PILOTAGE), louise);

            assertThat(vue.usager()).isEqualTo(louise.toString());
            assertThat(vue.enVigueur()).isEmpty();
            assertThat(vue.historique()).isEmpty();
        }

        @Test
        @DisplayName("12 heures par semaine d'aide à domicile : en clair, avec la décision, l'auteur et l'instant")
        void autorisation() {
            VueHeuresAutorisees vue = autoriser(commande("12", service("AIDE_A_DOMICILE"), LocalDate.of(2026, 11, 2),
                    LocalDate.of(2027, 5, 31), null));

            assertThat(vue.enVigueur()).hasSize(1);
            VueAutorisation aide = vue.enVigueur().getFirst();
            assertThat(aide.heures()).isEqualTo(new BigDecimal("12.00"));
            assertThat(aide.periodicite()).isEqualTo(Periodicite.SEMAINE);
            assertThat(aide.service().code()).isEqualTo("AIDE_A_DOMICILE");
            assertThat(aide.service().libelle()).isEqualTo("Aide à domicile");
            assertThat(aide.besoins()).isEqualTo("Aide au bain");
            assertThat(aide.du()).isEqualTo(LocalDate.of(2026, 11, 2));
            assertThat(aide.au()).isEqualTo(LocalDate.of(2027, 5, 31));
            assertThat(aide.decideeLe()).isEqualTo(LocalDate.of(2026, 10, 28));
            assertThat(aide.reference()).isEqualTo("D-2026-118");
            assertThat(aide.etat()).isEqualTo(Etat.EN_VIGUEUR);
            assertThat(aide.remplace()).isNull();
            assertThat(aide.remplaceePar()).isNull();
            assertThat(aide.inscritePar()).isEqualTo("inf.tremblay");
            assertThat(aide.inscriteLe()).isEqualTo(MAINTENANT);
            assertThat(gerer.consulter(en(Role.ROLE_TS_INSCRIPTION), louise).historique()).containsExactly(aide);
        }

        @Test
        @DisplayName("une décision nouvelle remplace l'ancienne, qui reste à l'historique; à venir et échue se disent")
        void remplacement() {
            VueHeuresAutorisees premiere = autoriser(commande("12", service("AIDE_A_DOMICILE"),
                    LocalDate.of(2026, 1, 5), null, null));
            String ancienne = premiere.historique().getFirst().identifiant();
            autoriser(commande("4", service("SOINS_INFIRMIERS"), LocalDate.of(2026, 1, 5), LocalDate.of(2026, 6, 30),
                    null));
            autoriser(new CommandeAutorisation(new BigDecimal("40"), Periodicite.MOIS, service("SOINS_INFIRMIERS"),
                    null, LocalDate.of(2026, 12, 1), null, LocalDate.of(2026, 11, 14), null, null));
            VueHeuresAutorisees vue = autoriser(commande("15", service("AIDE_A_DOMICILE"), LocalDate.of(2026, 11, 1),
                    null, UUID.fromString(ancienne)));

            assertThat(vue.historique()).extracting(VueAutorisation::heures, VueAutorisation::etat).containsExactly(
                    tuple(new BigDecimal("40.00"), Etat.A_VENIR), tuple(new BigDecimal("15.00"), Etat.EN_VIGUEUR),
                    tuple(new BigDecimal("4.00"), Etat.ECHUE), tuple(new BigDecimal("12.00"), Etat.REMPLACEE));
            assertThat(vue.enVigueur()).extracting(VueAutorisation::heures)
                    .containsExactly(new BigDecimal("15.00"));
            VueAutorisation remplacee = vue.historique().get(3);
            assertThat(remplacee.remplaceePar()).isEqualTo(vue.enVigueur().getFirst().identifiant());
            assertThat(vue.enVigueur().getFirst().remplace()).isEqualTo(ancienne);
            assertThat(vue.historique().getFirst().besoins()).isNull();
            assertThat(vue.historique().getFirst().reference()).isNull();
            assertThat(vue.historique().getFirst().au()).isNull();
        }
    }

    @Nested
    @DisplayName("Refus")
    class Refus {

        @Test
        @DisplayName("lire exige la consultation de la fiche, inscrire sa modification")
        void permissions() {
            assertThatThrownBy(() -> gerer.consulter(en(Role.ROLE_TS_USAGER), louise)).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> gerer.autoriser(en(Role.ROLE_TS_PILOTAGE), louise, commande("12",
                    service("AIDE_A_DOMICILE"), AUJOURDHUI, null, null))).isInstanceOf(AccesRefuse.class);
            assertThat(autorisations.deLUsager(en(Role.ROLE_TS_PILOTAGE), louise)).isEmpty();
        }

        @Test
        @DisplayName("un usager inconnu ou d'un autre établissement est introuvable")
        void introuvable() {
            IdentifiantUsager inconnu = new IdentifiantUsager(UUID.randomUUID());
            assertThatThrownBy(() -> gerer.consulter(en(Role.ROLE_TS_INTERVENANT), inconnu))
                    .isInstanceOf(RessourceIntrouvable.class).hasMessage("Aucune fiche pour cet usager.");
            ContexteAutorisation voisin = new ContexteAutorisation("inf.voisin", VOISIN, Set.of(),
                    Set.of(Role.ROLE_TS_INTERVENANT));
            assertThatThrownBy(() -> gerer.autoriser(voisin, louise, null)).isInstanceOf(RessourceIntrouvable.class);
        }

        @Test
        @DisplayName("une saisie vide, sans service, d'un service inconnu ou au-delà de la période est refusée")
        void saisie() {
            ContexteAutorisation intervenante = en(Role.ROLE_TS_INTERVENANT);
            assertThatThrownBy(() -> gerer.autoriser(intervenante, louise, null)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessage("Inscrivez les heures autorisées : leur nombre par période, le service visé, la "
                            + "période de validité et la décision.");
            assertThatThrownBy(() -> autoriser(commande("12", null, AUJOURDHUI, null, null)))
                    .hasMessage("Une autorisation d'heures vise un service de la liste de l'établissement.");
            assertThatThrownBy(() -> autoriser(commande("12", UUID.randomUUID(), AUJOURDHUI, null, null)))
                    .isInstanceOf(RuntimeException.class);
            assertThatThrownBy(() -> autoriser(commande("169", service("AIDE_A_DOMICILE"), AUJOURDHUI, null, null)))
                    .hasMessage("On n'autorise pas plus d'heures que la période n'en compte.");
            assertThat(autorisations.deLUsager(intervenante, louise)).isEmpty();
        }

        @Test
        @DisplayName("on ne remplace qu'une autorisation de cet usager, pas déjà remplacée")
        void remplacementRefuse() {
            String ancienne = autoriser(commande("12", service("AIDE_A_DOMICILE"), AUJOURDHUI, null, null))
                    .historique().getFirst().identifiant();
            autoriser(commande("15", service("AIDE_A_DOMICILE"), AUJOURDHUI, null, UUID.fromString(ancienne)));

            assertThatThrownBy(() -> autoriser(commande("16", service("AIDE_A_DOMICILE"), AUJOURDHUI, null,
                    UUID.fromString(ancienne))))
                    .hasMessage("Cette autorisation est déjà remplacée : remplacez la plus récente.");
            assertThatThrownBy(() -> autoriser(commande("16", service("AIDE_A_DOMICILE"), AUJOURDHUI, null,
                    UUID.randomUUID()))).hasMessage("L'autorisation à remplacer n'est pas au dossier de cet usager.");
            assertThat(autorisations.deLUsager(en(Role.ROLE_TS_INTERVENANT), louise)).hasSize(2);
        }
    }
}
