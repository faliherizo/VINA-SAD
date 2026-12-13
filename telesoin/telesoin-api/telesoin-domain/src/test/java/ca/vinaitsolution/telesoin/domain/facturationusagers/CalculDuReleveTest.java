package ca.vinaitsolution.telesoin.domain.facturationusagers;

import static ca.vinaitsolution.telesoin.domain.facturationusagers.DecompteDesUsagersTest.episode;
import static ca.vinaitsolution.telesoin.domain.facturationusagers.DecompteDesUsagersTest.suivi;
import static ca.vinaitsolution.telesoin.domain.facturationusagers.GrilleDePrixTest.ICI;
import static ca.vinaitsolution.telesoin.domain.facturationusagers.GrilleDePrixTest.LE;
import static ca.vinaitsolution.telesoin.domain.facturationusagers.GrilleDePrixTest.prix;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.tenant.ContratDeLicence;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Calcul du relevé mensuel (US-630, B.2 et B.4 point 3)")
class CalculDuReleveTest {

    /** Contrat du 15 avril 2027 au 14 avril 2030, deux options d'un an dont une exercée. */
    static final ContratDeLicence CONTRAT = new ContratDeLicence(ICI, "Lot 1", LocalDate.of(2027, 4, 15),
            LocalDate.of(2030, 4, 14), 2, 1, null, 80, "Canada — Québec");

    static final GrilleDePrix GRILLE = new GrilleDePrix(ICI, 3, ModeleDeLicence.USAGERS, List.of(
            prix(ItemDuBordereau.ITEM_11, 1, "120.00", 10L), prix(ItemDuBordereau.ITEM_12, 1, "60.00", 2L),
            prix(ItemDuBordereau.ITEM_11, 2, "123.60", null)), 75, LE, "vina");

    private static CalculDuReleve.ReleveCalcule calculer(String mois, GrilleDePrix grille,
                                                         CalculDuReleve.CumulAnterieur anterieur) {
        return CalculDuReleve.calculer(new CalculDuReleve.Entrees(MoisDeFacturation.de(mois), CONTRAT, grille,
                List.of(suivi(1, 1, LocalDate.of(2027, 4, 20), null), suivi(2, 2, LocalDate.of(2027, 5, 2), null),
                        suivi(3, 3, LocalDate.of(2027, 5, 3), null)),
                Map.of(episode(2), TypeDeSuivi.COURT_TERME, episode(3), TypeDeSuivi.COURT_TERME), anterieur));
    }

    @Test
    @DisplayName("montant : nombre d'usagers par type × coût annuel ÷ 12, au prix de l'année du contrat")
    void montant() {
        TotauxDuReleve totaux = calculer("2027-05", GRILLE, CalculDuReleve.CumulAnterieur.AUCUN).totaux();

        assertThat(totaux.anneeDuContrat()).isEqualTo(1);
        assertThat(totaux.versionDeLaGrille()).isEqualTo(3);
        assertThat(totaux.modele()).isEqualTo(ModeleDeLicence.USAGERS);
        assertThat(totaux.courtTerme().facturables()).isEqualTo(2);
        assertThat(totaux.courtTerme().montant()).hasToString("10.00");
        assertThat(totaux.longTerme().facturables()).isEqualTo(1);
        assertThat(totaux.longTerme().montant()).hasToString("10.00");
        assertThat(totaux.montantTotal()).hasToString("20.00");
        assertThat(totaux.estFacturable()).isTrue();
        assertThat(totaux.du(TypeDeSuivi.LONG_TERME)).isSameAs(totaux.longTerme());
        assertThat(totaux.du(TypeDeSuivi.COURT_TERME)).isSameAs(totaux.courtTerme());
    }

    @Test
    @DisplayName("le cumul de l'année se compare au volume du bordereau, au prorata et au seuil d'alerte")
    void cumul() {
        TotauxDuReleve totaux = calculer("2027-05", GRILLE, new CalculDuReleve.CumulAnterieur(15, 9)).totaux();

        // court terme : 15 + 2 = 17 usagers-mois pour 2 × 12 = 24 prévus : 70 %, sous le seuil de 75 %.
        assertThat(totaux.courtTerme().cumul()).isEqualTo(new CumulAuVolume(17, 2L, 70L, 13L, false));
        // long terme : 9 + 1 = 10 usagers-mois pour 120 prévus; au 2e mois de l'année, le prorata est de 20.
        assertThat(totaux.longTerme().cumul()).isEqualTo(new CumulAuVolume(10, 10L, 8L, -10L, false));
        TotauxDuReleve alerte = calculer("2027-05", GRILLE, new CalculDuReleve.CumulAnterieur(16, 0)).totaux();
        assertThat(alerte.courtTerme().cumul().alerte()).isTrue();
        assertThat(alerte.courtTerme().cumul().consommation()).isEqualTo(75L);
    }

    @Test
    @DisplayName("un coût absent de la grille laisse le relevé sans montant, et le volume absent sans consommation")
    void sansCout() {
        TotauxDuReleve an2 = calculer("2028-05", GRILLE, CalculDuReleve.CumulAnterieur.AUCUN).totaux();
        assertThat(an2.anneeDuContrat()).isEqualTo(2);
        assertThat(an2.longTerme().coutUnitaireAnnuel()).hasToString("123.60");
        assertThat(an2.longTerme().cumul().consommation()).isNull();
        assertThat(an2.courtTerme().montant()).isNull();
        assertThat(an2.montantTotal()).isNull();
        assertThat(an2.estFacturable()).isFalse();
        GrilleDePrix volumeNul = new GrilleDePrix(ICI, 1, ModeleDeLicence.USAGERS,
                List.of(prix(ItemDuBordereau.ITEM_11, 1, "1", 0L)), 80, LE, "v");
        assertThat(calculer("2027-05", volumeNul, CalculDuReleve.CumulAnterieur.AUCUN).totaux().longTerme().cumul())
                .isEqualTo(new CumulAuVolume(1, 0L, null, null, false));
        GrilleDePrix courtTermeSeul = new GrilleDePrix(ICI, 1, ModeleDeLicence.USAGERS,
                List.of(prix(ItemDuBordereau.ITEM_12, 1, "60.00", 2L)), 80, LE, "v");
        TotauxDuReleve sansLongTerme = calculer("2027-05", courtTermeSeul, CalculDuReleve.CumulAnterieur.AUCUN)
                .totaux();
        assertThat(sansLongTerme.courtTerme().montant()).hasToString("10.00");
        assertThat(sansLongTerme.longTerme().montant()).isNull();
        assertThat(sansLongTerme.montantTotal()).isNull();
    }

    @Test
    @DisplayName("sous le modèle par utilisateur, le relevé compte les usagers mais ne porte aucun montant")
    void modeleUtilisateurs() {
        GrilleDePrix utilisateurs = new GrilleDePrix(ICI, 1, ModeleDeLicence.UTILISATEURS,
                List.of(prix(ItemDuBordereau.ITEM_5, 1, "72", 72L)), 80, LE, "v");
        TotauxDuReleve totaux = calculer("2027-05", utilisateurs, CalculDuReleve.CumulAnterieur.AUCUN).totaux();
        assertThat(totaux.effectifs().facturablesCourtTerme()).isEqualTo(2);
        assertThat(totaux.montantTotal()).isNull();
    }

    @Test
    @DisplayName("l'année et le rang du mois suivent la date anniversaire du contrat; hors période, pas de relevé")
    void positionDansLeContrat() {
        assertThat(PositionDansLeContrat.de(CONTRAT, MoisDeFacturation.de("2027-04")))
                .isEqualTo(new PositionDansLeContrat(1, 1));
        assertThat(PositionDansLeContrat.de(CONTRAT, MoisDeFacturation.de("2028-03")))
                .isEqualTo(new PositionDansLeContrat(1, 12));
        assertThat(PositionDansLeContrat.de(CONTRAT, MoisDeFacturation.de("2028-04")))
                .isEqualTo(new PositionDansLeContrat(2, 1));
        assertThat(PositionDansLeContrat.de(CONTRAT, MoisDeFacturation.de("2028-05")))
                .isEqualTo(new PositionDansLeContrat(2, 2));
        // l'option exercée prolonge le contrat jusqu'au 14 avril 2031
        assertThat(PositionDansLeContrat.de(CONTRAT, MoisDeFacturation.de("2031-04")).annee()).isEqualTo(5);
        assertThat(new PositionDansLeContrat(2, 3).premierMoisDeLAnnee(MoisDeFacturation.de("2028-07")))
                .hasToString("2028-05");
        assertThatThrownBy(() -> PositionDansLeContrat.de(CONTRAT, MoisDeFacturation.de("2027-03")))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("hors de la période");
        assertThatThrownBy(() -> PositionDansLeContrat.de(CONTRAT, MoisDeFacturation.de("2031-05")))
                .isInstanceOf(RegleMetierViolee.class);
    }

    @Test
    @DisplayName("refuse des entrées incomplètes, ou une grille d'un autre établissement")
    void entrees() {
        MoisDeFacturation mai = MoisDeFacturation.de("2027-05");
        CalculDuReleve.CumulAnterieur aucun = CalculDuReleve.CumulAnterieur.AUCUN;
        assertThatThrownBy(() -> new CalculDuReleve.Entrees(null, CONTRAT, GRILLE, null, null, aucun))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new CalculDuReleve.Entrees(mai, null, GRILLE, null, null, aucun))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new CalculDuReleve.Entrees(mai, CONTRAT, null, null, null, aucun))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new CalculDuReleve.Entrees(mai, CONTRAT, GRILLE, null, null, null))
                .isInstanceOf(RegleMetierViolee.class);
        GrilleDePrix ailleurs = new GrilleDePrix(IdentifiantEtablissement.abitibiTemiscamingue(), 1,
                ModeleDeLicence.USAGERS, List.of(), 80, LE, "v");
        assertThatThrownBy(() -> new CalculDuReleve.Entrees(mai, CONTRAT, ailleurs, null, null, aucun))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("établissement du contrat");
        CalculDuReleve.ReleveCalcule vide = CalculDuReleve.calculer(
                new CalculDuReleve.Entrees(mai, CONTRAT, GRILLE, null, null, aucun));
        assertThat(vide.facturables()).isEmpty();
        assertThat(vide.totaux().montantTotal()).isEqualTo(Montant.ZERO);
    }
}
