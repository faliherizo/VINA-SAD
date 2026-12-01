package ca.vinaitsolution.telesoin.application.rapport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.CiblesDIndicateursEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.ReferentielsDEssai;
import ca.vinaitsolution.telesoin.application.rapport.GererLesCiblesDIndicateurs.CommandeCible;
import ca.vinaitsolution.telesoin.application.rapport.GererLesCiblesDIndicateurs.VueCibles;
import ca.vinaitsolution.telesoin.application.rapport.GererLesCiblesDIndicateurs.VueVersion;
import ca.vinaitsolution.telesoin.domain.demande.ReferentielsDesDemandes;
import ca.vinaitsolution.telesoin.domain.organisation.ReferentielsDeLOrganisation;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.rapport.CibleDIndicateur;
import ca.vinaitsolution.telesoin.domain.rapport.IndicateurCible;
import ca.vinaitsolution.telesoin.domain.rapport.NiveauDeRegroupement;
import ca.vinaitsolution.telesoin.domain.rapport.PorteeDeCible;
import ca.vinaitsolution.telesoin.domain.rapport.StatistiqueCiblee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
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
import org.junit.jupiter.api.Test;

/**
 * Addenda 1, Q33 (ADR-0175) — les cibles de Santé Québec applicables au SAD, fixées par l'établissement, versionnées en
 * ajout seul, lues par qui consulte les rapports et déclarées par le pilotage.
 */
@DisplayName("Cibles des indicateurs d'attente (addenda 1, Q33; ADR-0175)")
class CiblesDIndicateursApplicationTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2026-11-15T17:00:00Z");
    private static final LocalDate AUJOURDHUI = LocalDate.of(2026, 11, 15);
    private static final CalendrierDesEtablissements CALENDRIER = etablissement -> Clock.fixed(MAINTENANT,
            ZoneOffset.UTC);

    private CiblesDIndicateursEnMemoire depot;
    private ReferentielsDEssai referentiels;
    private GererLesCiblesDIndicateurs gerer;

    @BeforeEach
    void preparer() {
        depot = new CiblesDIndicateursEnMemoire();
        referentiels = new ReferentielsDEssai();
        AtomicLong compteur = new AtomicLong();
        gerer = new GererLesCiblesDIndicateurs(depot, referentiels.consultation(), CALENDRIER,
                () -> new UUID(0x560, compteur.incrementAndGet()));
    }

    private static ContexteAutorisation en(Role role, String... permissions) {
        return permissions.length == 0 ? new ContexteAutorisation("pilote.sad", ICI, Set.of(), Set.of(role))
                : new ContexteAutorisation("pilote.sad", ICI, Set.of(), Set.of(role), Set.of(permissions));
    }

    private static CommandeCible etablissement(String valeur, LocalDate du) {
        return new CommandeCible("USAGERS_EN_ATTENTE", "NOMBRE", "ETABLISSEMENT", null,
                valeur == null ? null : new BigDecimal(valeur), du, null, "Entente de gestion");
    }

    @Test
    @DisplayName("aucune cible n'est livrée : la liste est vide, les indicateurs et leurs statistiques sont offerts")
    void aucuneCibleLivree() {
        VueCibles vue = gerer.consulter(en(Role.ROLE_TS_PILOTAGE));

        assertThat(vue.versions()).isEmpty();
        assertThat(vue.aujourdHui()).isEqualTo(AUJOURDHUI);
        assertThat(vue.peutDeclarer()).isTrue();
        assertThat(vue.indicateurs()).extracting(GererLesCiblesDIndicateurs.VueIndicateur::code)
                .containsExactly("USAGERS_EN_ATTENTE", "DUREE_DE_L_ATTENTE");
        assertThat(vue.indicateurs().get(1).statistiques()).containsExactly("MOYENNE", "MEDIANE", "PERCENTILE_90");
        assertThat(vue.indicateurs().get(1).rapport()).isEqualTo("duree_attente_premier_service");
        assertThat(vue.regroupements()).containsOnlyKeys("PROGRAMME", "SERVICE", "PRIORITE");
        assertThat(vue.regroupements().get("SERVICE")).extracting(choix -> choix.code())
                .containsExactly("SOINS_INFIRMIERS", "AIDE_A_DOMICILE");
    }

    @Test
    @DisplayName("une nouvelle version s'ajoute; la précédente reste, remplacée, et l'acte est imputé")
    void versions() {
        gerer.declarer(en(Role.ROLE_TS_PILOTAGE), etablissement("5", LocalDate.of(2026, 1, 1)));
        VueCibles vue = gerer.declarer(en(Role.ROLE_TS_PILOTAGE), etablissement("3", LocalDate.of(2026, 6, 1)));

        assertThat(vue.versions()).extracting(VueVersion::valeur, VueVersion::etat).containsExactly(
                org.assertj.core.groups.Tuple.tuple(new BigDecimal("3"), "EN_VIGUEUR"),
                org.assertj.core.groups.Tuple.tuple(new BigDecimal("5"), "REMPLACEE"));
        VueVersion derniere = vue.versions().getFirst();
        assertThat(derniere.unite()).isEqualTo("USAGERS");
        assertThat(derniere.regroupement()).isNull();
        assertThat(derniere.declareePar()).isEqualTo("pilote.sad");
        assertThat(derniere.declareeLe()).isEqualTo(MAINTENANT);
        assertThat(derniere.source()).isEqualTo("Entente de gestion");
        assertThat(depot.versions(en(Role.ROLE_TS_PILOTAGE))).hasSize(2);
    }

    @Test
    @DisplayName("une cible de service nomme une valeur active du référentiel des services, lue en clair")
    void cibleDUnService() {
        UUID soins = referentiels.valeur(ICI, ReferentielsDeLOrganisation.SERVICE_OFFERT, "SOINS_INFIRMIERS");

        VueCibles vue = gerer.declarer(en(Role.ROLE_TS_PILOTAGE), new CommandeCible("DUREE_DE_L_ATTENTE", "MEDIANE",
                "SERVICE", soins, new BigDecimal("30"), LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31), null));

        VueVersion version = vue.versions().getFirst();
        assertThat(version.regroupement().libelle()).isEqualTo("Soins infirmiers");
        assertThat(version.unite()).isEqualTo("JOURS");
        assertThat(version.au()).isEqualTo(LocalDate.of(2026, 12, 31));
        assertThat(version.niveau()).isEqualTo("SERVICE");
    }

    @Test
    @DisplayName("une valeur retirée du référentiel reste à l'historique, sans libellé ni identifiant montré")
    void valeurRetiree() {
        depot.declarer(new CibleDIndicateur(new UUID(1, 1), ICI, IndicateurCible.USAGERS_EN_ATTENTE,
                StatistiqueCiblee.NOMBRE, new PorteeDeCible(NiveauDeRegroupement.PRIORITE,
                new IdentifiantValeur(new UUID(9, 9))), null, new CibleDIndicateur.Validite(AUJOURDHUI, null), null,
                new CibleDIndicateur.Declaration("pilote.sad", MAINTENANT)));

        VueVersion version = gerer.consulter(en(Role.ROLE_TS_EXTRACTION)).versions().getFirst();

        assertThat(version.regroupement().libelle()).isEmpty();
        assertThat(version.regroupement().active()).isFalse();
        assertThat(version.valeur()).isNull();
    }

    @Test
    @DisplayName("qui consulte sans pouvoir déclarer ne reçoit pas les valeurs à viser")
    void lectureSeule() {
        VueCibles vue = gerer.consulter(en(Role.ROLE_TS_EXTRACTION));

        assertThat(vue.peutDeclarer()).isFalse();
        assertThat(vue.regroupements()).isEmpty();
    }

    @Test
    @DisplayName("lire exige les rapports, déclarer exige le pilotage ou rapports.cibles.gerer")
    void droits() {
        assertThatThrownBy(() -> gerer.consulter(en(Role.ROLE_TS_INTERVENANT))).isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> gerer.declarer(en(Role.ROLE_TS_EXTRACTION),
                etablissement("1", AUJOURDHUI))).isInstanceOf(AccesRefuse.class);
        assertThat(gerer.declarer(en(Role.ROLE_TS_INTERVENANT, GererLesCiblesDIndicateurs.GERER,
                GererLesCiblesDIndicateurs.CONSULTER), etablissement("1", AUJOURDHUI)).versions()).hasSize(1);
    }

    @Test
    @DisplayName("refus typés : commande absente, indicateur inconnu, portée sans valeur, valeur pour l'établissement")
    void refus() {
        ContexteAutorisation pilote = en(Role.ROLE_TS_PILOTAGE);
        UUID urgente = referentiels.valeur(ICI, ReferentielsDesDemandes.PRIORITE, "URGENTE");

        assertThatThrownBy(() -> gerer.declarer(pilote, null)).isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("Déclarez la cible");
        assertThatThrownBy(() -> gerer.declarer(pilote, new CommandeCible("DELAI", "NOMBRE", "ETABLISSEMENT", null,
                BigDecimal.ONE, AUJOURDHUI, null, null))).hasMessage("Valeur inconnue pour « indicateur » : « DELAI ».");
        assertThatThrownBy(() -> gerer.declarer(pilote, new CommandeCible("USAGERS_EN_ATTENTE", null, "ETABLISSEMENT",
                null, BigDecimal.ONE, AUJOURDHUI, null, null))).hasMessageContaining("« statistique »");
        assertThatThrownBy(() -> gerer.declarer(pilote, new CommandeCible("USAGERS_EN_ATTENTE", "NOMBRE", "PRIORITE",
                null, BigDecimal.ONE, AUJOURDHUI, null, null))).hasMessageContaining("nomme sa valeur");
        assertThatThrownBy(() -> gerer.declarer(pilote, new CommandeCible("USAGERS_EN_ATTENTE", "NOMBRE",
                "ETABLISSEMENT", urgente, BigDecimal.ONE, AUJOURDHUI, null, null))).hasMessageContaining("nomme sa valeur");
        assertThatThrownBy(() -> gerer.declarer(pilote, new CommandeCible("USAGERS_EN_ATTENTE", "NOMBRE", "TERRITOIRE",
                null, BigDecimal.ONE, AUJOURDHUI, null, null))).hasMessageContaining("« niveau »");
        assertThat(gerer.declarer(pilote, new CommandeCible("USAGERS_EN_ATTENTE", "NOMBRE", "PRIORITE", urgente,
                null, AUJOURDHUI, null, null)).versions().getFirst().regroupement().libelle()).isEqualTo("Urgente");
        assertThat(depot.versions(pilote)).hasSize(1);
    }
}
