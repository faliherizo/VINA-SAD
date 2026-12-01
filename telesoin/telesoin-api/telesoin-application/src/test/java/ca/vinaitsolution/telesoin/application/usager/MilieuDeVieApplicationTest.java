package ca.vinaitsolution.telesoin.application.usager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.FicheUsagerEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.ReferentielsDEssai;
import ca.vinaitsolution.telesoin.application.usager.GererLeMilieuDeVie.CommandeMilieu;
import ca.vinaitsolution.telesoin.application.usager.GererLeMilieuDeVie.VueMilieuxDeVie;
import ca.vinaitsolution.telesoin.application.usager.GererLeMilieuDeVie.VuePeriode;
import ca.vinaitsolution.telesoin.application.usager.GererLeMilieuDeVie.VueRessource;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.usager.MilieuxDeVieEnVigueur.LieuDeVie;
import ca.vinaitsolution.telesoin.domain.usager.ReferentielsDeLaFiche;
import ca.vinaitsolution.telesoin.domain.usager.RessourcesDesMilieuxDeVie;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Addenda 1, Q15 (ADR-0172) — le milieu de vie au dossier, déclaré depuis un jour, historisé, éventuellement chez une
 * ressource du répertoire des partenaires, et lu par la planification au jour d'une intervention.
 */
@DisplayName("Milieu de vie au dossier (addenda 1, Q15; ADR-0172)")
class MilieuDeVieApplicationTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantEtablissement VOISIN = IdentifiantEtablissement.abitibiTemiscamingue();
    private static final Instant MAINTENANT = Instant.parse("2026-11-15T17:00:00Z");
    private static final LocalDate AUJOURDHUI = LocalDate.of(2026, 11, 15);
    private static final CalendrierDesEtablissements CALENDRIER = etablissement -> Clock.fixed(MAINTENANT,
            ZoneOffset.UTC);
    private static final UUID PINS = UUID.fromString("00000000-0000-4000-8000-000000000558");
    private static final UUID FERMEE = UUID.fromString("00000000-0000-4000-8000-000000000559");

    private DepotsEnMemoire.Usagers usagers;
    private FicheUsagerEnMemoire.MilieuxDeVie milieux;
    private ReferentielsDEssai referentiels;
    private Repertoire repertoire;
    private GererLeMilieuDeVie gerer;
    private IdentifiantUsager louise;

    /** Le répertoire des partenaires vu par le port : une résidence active, une fermée, lues et comptées. */
    private static final class Repertoire implements RessourcesDesMilieuxDeVie {

        private final List<UUID> lectures = new ArrayList<>();

        @Override
        public List<RessourceDuMilieuDeVie> proposees(ContexteAutorisation contexte) {
            return List.of(new RessourceDuMilieuDeVie(PINS, "Résidence des Pins",
                    Optional.of("300, boulevard de Gaspé, Gaspé")));
        }

        @Override
        public Optional<RessourceDuMilieuDeVie> ressource(ContexteAutorisation contexte, UUID identifiant) {
            lectures.add(identifiant);
            if (identifiant.equals(PINS)) {
                return Optional.of(proposees(contexte).getFirst());
            }
            return identifiant.equals(FERMEE)
                    ? Optional.of(new RessourceDuMilieuDeVie(FERMEE, "Pavillon fermé", Optional.empty()))
                    : Optional.empty();
        }
    }

    @BeforeEach
    void preparer() {
        usagers = new DepotsEnMemoire.Usagers();
        milieux = new FicheUsagerEnMemoire.MilieuxDeVie();
        referentiels = new ReferentielsDEssai();
        repertoire = new Repertoire();
        AtomicLong compteur = new AtomicLong();
        gerer = new GererLeMilieuDeVie(new GererLeMilieuDeVie.Sources(usagers, milieux, repertoire,
                referentiels.consultation()), CALENDRIER, () -> new UUID(0x558, compteur.incrementAndGet()));
        Usager usager = Usager.inscrire(ICI, new Usager.Identite(new NumeroAssuranceMaladie("TREL48031212"),
                "Tremblay", "Louise", LocalDate.of(1948, 3, 12), "418-555-0100", null), SourceUsager.SAISIE_MANUELLE,
                MAINTENANT, "agent");
        usagers.enregistrer(usager);
        louise = usager.identifiant();
    }

    private static ContexteAutorisation en(Role role) {
        return new ContexteAutorisation("inf.tremblay", ICI, Set.of(), Set.of(role));
    }

    private UUID type(String code) {
        return referentiels.valeur(ICI, ReferentielsDeLaFiche.MILIEU_DE_VIE, code);
    }

    private VueMilieuxDeVie declarer(String type, UUID ressource, String precision, String adresse, LocalDate depuis) {
        return gerer.declarer(en(Role.ROLE_TS_INTERVENANT), louise,
                new CommandeMilieu(type(type), ressource, precision, adresse, depuis));
    }

    @Nested
    @DisplayName("Au dossier")
    class AuDossier {

        @Test
        @DisplayName("sans déclaration, aucun milieu n'est inventé; l'inscription voit les ressources à nommer")
        void vierge() {
            VueMilieuxDeVie vue = gerer.consulter(en(Role.ROLE_TS_INSCRIPTION), louise);

            assertThat(vue.usager()).isEqualTo(louise.toString());
            assertThat(vue.enVigueur()).isNull();
            assertThat(vue.periodes()).isEmpty();
            assertThat(vue.ressources()).containsExactly(new VueRessource(PINS.toString(), "Résidence des Pins",
                    "300, boulevard de Gaspé, Gaspé"));
        }

        @Test
        @DisplayName("un déménagement en RPA : la RPA en vigueur, le domicile jusqu'à la veille, l'auteur et l'instant")
        void demenagement() {
            declarer("DOMICILE", null, null, "12, rue des Érables, Gaspé", LocalDate.of(2026, 1, 5));
            VueMilieuxDeVie vue = declarer("RPA", PINS, "  Chambre 12 ", null, LocalDate.of(2026, 11, 2));

            VuePeriode rpa = vue.enVigueur();
            assertThat(rpa.type().code()).isEqualTo("RPA");
            assertThat(rpa.ressource().nom()).isEqualTo("Résidence des Pins");
            assertThat(rpa.adresse()).as("sans adresse saisie, celle de la ressource")
                    .isEqualTo("300, boulevard de Gaspé, Gaspé");
            assertThat(rpa.precision()).isEqualTo("Chambre 12");
            assertThat(rpa.milieu()).isEqualTo("Résidence privée pour aînés (RPA) — Résidence des Pins, Chambre 12");
            assertThat(rpa.declarePar()).isEqualTo("inf.tremblay");
            assertThat(rpa.declareLe()).isEqualTo(MAINTENANT);
            assertThat(rpa.jusquAu()).isNull();
            assertThat(vue.periodes()).hasSize(2);
            VuePeriode domicile = vue.periodes().get(1);
            assertThat(domicile.milieu()).isEqualTo("Domicile");
            assertThat(domicile.ressource()).isNull();
            assertThat(domicile.jusquAu()).isEqualTo(LocalDate.of(2026, 11, 1));
            assertThat(domicile.enVigueur()).isFalse();
            assertThat(domicile.remplacee()).isFalse();
        }

        @Test
        @DisplayName("l'adresse saisie l'emporte sur celle de la ressource; une ressource sans adresse l'exige")
        void adresseSaisie() {
            VueMilieuxDeVie vue = declarer("RPA", PINS, null, "8, rue du Quai, Gaspé", LocalDate.of(2026, 11, 2));
            assertThat(vue.enVigueur().adresse()).isEqualTo("8, rue du Quai, Gaspé");

            assertThatThrownBy(() -> declarer("RI", FERMEE, null, " ", LocalDate.of(2026, 11, 3)))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessage("Un milieu de vie a une adresse : celle où l'on intervient.");
        }

        @Test
        @DisplayName("un milieu passé nomme encore sa ressource, lue une fois par requête")
        void ressourceLueUneFois() {
            declarer("RI", FERMEE, null, "1, rue A", LocalDate.of(2026, 1, 5));
            declarer("RI", FERMEE, null, "1, rue A", LocalDate.of(2026, 2, 5));
            repertoire.lectures.clear();

            VueMilieuxDeVie vue = gerer.consulter(en(Role.ROLE_TS_PILOTAGE), louise);

            assertThat(vue.periodes()).extracting(periode -> periode.ressource().nom()).containsOnly("Pavillon fermé");
            assertThat(vue.periodes().getFirst().ressource().adresse()).isNull();
            assertThat(repertoire.lectures).containsExactly(FERMEE);
            assertThat(vue.ressources()).as("le pilotage ne modifie pas la fiche : rien à nommer").isEmpty();
        }

        @Test
        @DisplayName("une correction du même jour remplace sans effacer; un milieu annoncé n'est pas encore en vigueur")
        void correctionEtAnnonce() {
            declarer("RPA", null, null, "300, boulevard de Gaspé", LocalDate.of(2026, 11, 2));
            declarer("RI", null, null, "8, rue du Quai", LocalDate.of(2026, 11, 2));
            VueMilieuxDeVie vue = declarer("RTF", null, null, "4, rue B", LocalDate.of(2026, 12, 15));

            assertThat(vue.enVigueur().type().code()).isEqualTo("RI");
            assertThat(vue.periodes()).extracting(periode -> periode.type().code(), VuePeriode::remplacee,
                    VuePeriode::enVigueur).containsExactly(
                    org.assertj.core.groups.Tuple.tuple("RTF", false, false),
                    org.assertj.core.groups.Tuple.tuple("RI", false, true),
                    org.assertj.core.groups.Tuple.tuple("RPA", true, false));
            assertThat(vue.periodes().get(1).jusquAu()).isEqualTo(LocalDate.of(2026, 12, 14));
        }
    }

    @Nested
    @DisplayName("Refus")
    class Refus {

        @Test
        @DisplayName("lire exige la consultation de la fiche, déclarer sa modification")
        void permissions() {
            assertThatThrownBy(() -> gerer.consulter(en(Role.ROLE_TS_USAGER), louise)).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> gerer.declarer(en(Role.ROLE_TS_PILOTAGE), louise, new CommandeMilieu(
                    type("DOMICILE"), null, null, "x", AUJOURDHUI))).isInstanceOf(AccesRefuse.class);
            assertThat(milieux.deLUsager(en(Role.ROLE_TS_PILOTAGE), louise)).isEmpty();
        }

        @Test
        @DisplayName("un usager inconnu ou d'un autre établissement est introuvable")
        void introuvable() {
            IdentifiantUsager inconnu = new IdentifiantUsager(UUID.randomUUID());
            assertThatThrownBy(() -> gerer.consulter(en(Role.ROLE_TS_INTERVENANT), inconnu))
                    .isInstanceOf(RessourceIntrouvable.class).hasMessage("Aucune fiche pour cet usager.");
            ContexteAutorisation voisin = new ContexteAutorisation("inf.voisin", VOISIN, Set.of(),
                    Set.of(Role.ROLE_TS_INTERVENANT));
            assertThatThrownBy(() -> gerer.declarer(voisin, louise, null)).isInstanceOf(RessourceIntrouvable.class);
        }

        @Test
        @DisplayName("une déclaration vide, un type inconnu, une ressource hors répertoire ou sans jour sont refusés")
        void saisie() {
            ContexteAutorisation intervenante = en(Role.ROLE_TS_INTERVENANT);
            assertThatThrownBy(() -> gerer.declarer(intervenante, louise, null)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessage("Déclarez le milieu de vie : son type, son adresse et le jour depuis lequel l'usager "
                            + "y vit.");
            assertThatThrownBy(() -> gerer.declarer(intervenante, louise, new CommandeMilieu(null, null, null, "x",
                    AUJOURDHUI))).hasMessage("Un milieu de vie précise son type : domicile, RPA, RI, RTF…");
            assertThatThrownBy(() -> gerer.declarer(intervenante, louise, new CommandeMilieu(UUID.randomUUID(), null,
                    null, "x", AUJOURDHUI))).isInstanceOf(RuntimeException.class);
            assertThatThrownBy(() -> declarer("RPA", UUID.randomUUID(), null, "x", AUJOURDHUI))
                    .hasMessage("Cette ressource n'est pas au répertoire des partenaires de l'établissement.");
            assertThatThrownBy(() -> declarer("RPA", null, null, "x", null))
                    .hasMessage("Un milieu de vie dit depuis quel jour l'usager y vit.");
            assertThat(milieux.deLUsager(intervenante, louise)).isEmpty();
        }
    }

    @Nested
    @DisplayName("Port offert à la planification")
    class PortDeLaPlanification {

        @Test
        @DisplayName("au jour d'une intervention : le milieu en clair, son adresse et son premier jour; sinon rien")
        void auJour() {
            MilieuxDeVieEnVigueurDeLaFiche port = new MilieuxDeVieEnVigueurDeLaFiche(milieux, repertoire,
                    referentiels.consultation());
            declarer("DOMICILE", null, null, "12, rue des Érables, Gaspé", LocalDate.of(2026, 1, 5));
            declarer("RPA", PINS, null, null, LocalDate.of(2026, 12, 1));
            ContexteAutorisation sansDroit = en(Role.ROLE_TS_USAGER);

            assertThat(port.le(sansDroit, louise, LocalDate.of(2025, 12, 31))).isEmpty();
            assertThat(port.le(sansDroit, louise, LocalDate.of(2026, 11, 30)))
                    .contains(new LieuDeVie("Domicile", "12, rue des Érables, Gaspé", LocalDate.of(2026, 1, 5)));
            assertThat(port.le(sansDroit, louise, LocalDate.of(2026, 12, 1))).contains(new LieuDeVie(
                    "Résidence privée pour aînés (RPA) — Résidence des Pins", "300, boulevard de Gaspé, Gaspé",
                    LocalDate.of(2026, 12, 1)));
        }
    }
}
