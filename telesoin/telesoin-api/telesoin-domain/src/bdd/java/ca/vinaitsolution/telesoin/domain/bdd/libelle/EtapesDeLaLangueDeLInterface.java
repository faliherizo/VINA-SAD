package ca.vinaitsolution.telesoin.domain.bdd.libelle;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.alerte.Alerte;
import ca.vinaitsolution.telesoin.domain.alerte.NiveauAlerte;
import ca.vinaitsolution.telesoin.domain.alerte.SignalementAlerte;
import ca.vinaitsolution.telesoin.domain.identite.CatalogueDesPermissions;
import ca.vinaitsolution.telesoin.domain.identite.ModeleDeRole;
import ca.vinaitsolution.telesoin.domain.identite.RoleDEtablissement;
import ca.vinaitsolution.telesoin.domain.identite.RolesDEtablissement;
import ca.vinaitsolution.telesoin.domain.libelle.CatalogueDesLibelles;
import ca.vinaitsolution.telesoin.domain.libelle.CleDeLibelle;
import ca.vinaitsolution.telesoin.domain.libelle.LangueDeLibelle;
import ca.vinaitsolution.telesoin.domain.libelle.SurchargeDeLibelle;
import ca.vinaitsolution.telesoin.domain.libelle.SurchargesDeLibelles;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import ca.vinaitsolution.telesoin.domain.protocole.Seuil;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Étapes de l'interface servie en anglais et des dernières listes codées administrées (critère 1.2, US-460,
 * ADR-0108).
 */
public class EtapesDeLaLangueDeLInterface {

    private static final LangueDeLibelle ANGLAIS = new LangueDeLibelle("en");
    private static final Instant MAINTENANT = Instant.parse("2027-03-02T17:00:00Z");
    private static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("SQ-CN");
    private static final String TRAITER = "telesurveillance.alertes.traiter";
    private static final String CONSULTER = "telesurveillance.alertes.consulter";
    private static final CatalogueDesPermissions CATALOGUE = CatalogueDesPermissions.depuis(CatalogueDesModules.constituer(
            List.of(DescripteurDeModule.declarer("plateforme", "1", Set.of(), Set.of("plateforme"), true),
                    DescripteurDeModule.declarer("telesurveillance", "1", Set.of("plateforme"), Set.of("alerte"), false)
                            .avecPermissions("alertes.traiter", "alertes.consulter"))));

    private final AtomicLong compteur = new AtomicLong();
    private final List<SurchargeDeLibelle> historique = new ArrayList<>();
    private CatalogueDesLibelles catalogue;
    private RolesDEtablissement roles;
    private RoleDEtablissement depart;
    private Alerte alerte;
    private Duration delaiDeLEtablissement;
    private RegleMetierViolee refus;

    @Etantdonné("des libellés livrés dont {string} vaut {string} en {string} et {string} en {string}")
    public void livresDansLesDeux(String cle, String francais, String fr, String anglais, String en) {
        catalogue = CatalogueDesLibelles.constituer(Map.of(new LangueDeLibelle(fr), Map.of(new CleDeLibelle(cle), francais),
                new LangueDeLibelle(en), Map.of(new CleDeLibelle(cle), anglais)));
    }

    @Etantdonné("des libellés livrés dont {string} vaut {string} en {string} seulement")
    public void livresEnFrancais(String cle, String francais, String fr) {
        catalogue = CatalogueDesLibelles.constituer(Map.of(new LangueDeLibelle(fr), Map.of(new CleDeLibelle(cle), francais),
                ANGLAIS, Map.of()));
    }

    @Quand("des libellés livrés déclarent {string} en {string} seulement")
    public void cleAnglaiseSeulement(String cle, String en) {
        try {
            CatalogueDesLibelles.constituer(Map.of(LangueDeLibelle.FRANCAIS, Map.of(),
                    new LangueDeLibelle(en), Map.of(new CleDeLibelle(cle), "Title")));
        } catch (RegleMetierViolee refuse) {
            refus = refuse;
        }
    }

    @Quand("sa traduction {string} est livrée en {string} par {string}")
    public void traductionLivree(String cle, String langue, String texte) {
        try {
            CatalogueDesLibelles.constituer(Map.of(LangueDeLibelle.FRANCAIS, catalogue.livres(LangueDeLibelle.FRANCAIS),
                    new LangueDeLibelle(langue), Map.of(new CleDeLibelle(cle), texte)));
        } catch (RegleMetierViolee refuse) {
            refus = refuse;
        }
    }

    @Quand("l'établissement renomme {string} en {string} par {string}")
    public void renommer(String cle, String langue, String texte) {
        historique.add(new SurchargesDeLibelles(catalogue, historique).surcharger(new CleDeLibelle(cle),
                new LangueDeLibelle(langue), texte, "admin", MAINTENANT));
    }

    @Alors("le libellé {string} se lit {string} en {string}")
    public void seLit(String cle, String attendu, String langue) {
        assertThat(new SurchargesDeLibelles(catalogue, historique).effectifs(new LangueDeLibelle(langue)))
                .containsEntry(new CleDeLibelle(cle), attendu);
    }

    @Alors("les libellés livrés sont refusés parce que {string}")
    public void libellesRefuses(String raison) {
        assertThat(refus).isNotNull();
        assertThat(refus.getMessage()).contains(raison);
    }

    @Etantdonné("le rôle de départ {string} de l'établissement")
    public void roleDeDepart(String libelle) {
        roles = RolesDEtablissement.semer(ICI, List.of(ModeleDeRole.de(Role.ROLE_TS_INTERVENANT, libelle, true,
                TRAITER, CONSULTER)), () -> new UUID(460, compteur.incrementAndGet()));
        depart = roles.roles().getFirst();
    }

    @Quand("l'administration le renomme {string} sans toucher ses permissions")
    public void renommerLeRole(String libelle) {
        roles = roles.modifier(depart.id(), libelle, depart.permissions(), CATALOGUE);
    }

    @Quand("l'administration le renomme {string} en lui retirant une permission")
    public void renommerEnRetirant(String libelle) {
        try {
            roles = roles.modifier(depart.id(), libelle, Set.of(CONSULTER), CATALOGUE);
        } catch (RegleMetierViolee refuse) {
            refus = refuse;
        }
    }

    @Alors("le rôle de départ s'appelle {string}, avec les permissions et le rôle codé du modèle")
    public void renomme(String libelle) {
        RoleDEtablissement apres = roles.role(depart.id());
        assertThat(apres.libelle()).isEqualTo(libelle);
        assertThat(apres.permissions()).containsExactlyInAnyOrder(TRAITER, CONSULTER);
        assertThat(apres.roleDeDepart()).isEqualTo(Role.ROLE_TS_INTERVENANT);
    }

    @Alors("le rôle est refusé parce que {string}")
    public void roleRefuse(String raison) {
        assertThat(refus).isNotNull();
        assertThat(refus.getMessage()).contains(raison);
        assertThat(roles.role(depart.id()).libelle()).isEqualTo(depart.libelle());
    }

    @Etantdonné("une alerte {string} générée il y a {int} minutes")
    public void alerte(String niveau, int minutes) {
        alerte = Alerte.generer(new SignalementAlerte(new IdentifiantUsager(UUID.randomUUID()), ICI, "SPO2-BAS",
                "Saturation à 88 %, hors des bornes ≥ 92", NiveauAlerte.valueOf(niveau), Parametre.SATURATION_OXYGENE,
                new BigDecimal("88"), Seuil.auMoins(92), 1, UUID.randomUUID(), null),
                MAINTENANT.minus(Duration.ofMinutes(minutes)));
    }

    @Quand("l'établissement fixe à {int} minutes le délai de prise en charge de ce niveau")
    public void delai(int minutes) {
        delaiDeLEtablissement = Duration.ofMinutes(minutes);
    }

    @Alors("l'escalade est requise")
    public void escaladeRequise() {
        assertThat(alerte.exigeEscalade(MAINTENANT, delaiDeLEtablissement)).isTrue();
    }

    @Alors("l'escalade n'est pas requise selon le délai livré du niveau")
    public void pasDEscalade() {
        assertThat(alerte.exigeEscalade(MAINTENANT)).isFalse();
    }
}
