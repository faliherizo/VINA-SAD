package ca.vinaitsolution.telesoin.infrastructure.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partenaire.NatureDAvis;
import ca.vinaitsolution.telesoin.domain.partenaire.ReglesDuTypeDePartenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.VersionDesReglesDuType;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.lang.reflect.Field;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

/**
 * Identifiants, clés composites et chemins que les SGBD ne provoquent pas à la demande, pour les dépôts JPA du lot h-6
 * (US-609-h6, ADR-0229) : l'identifiant que Spring Data voit est celui de la clé primaire; une clé composite vaut par
 * ses seules composantes; seul un refus d'unicité devient le refus métier « rechargez » d'une publication de règles,
 * tout autre refus d'intégrité remonte tel quel; un code de service se rapporte d'abord au code, puis au code externe.
 * La relecture, les factories et les refus eux-mêmes sont éprouvés par les suites de contrat sur les deux SGBD.
 */
@DisplayName("Entités JPA des partenaires et de la facturation : identifiant, clés composites, refus")
class EntitesDesPartenairesEtDeLaFacturationJpaTest {

    private static final UUID UN = UUID.randomUUID();
    private static final UUID DEUX = UUID.randomUUID();
    private static final Instant LE = Instant.parse("2026-11-02T14:00:00Z");

    private static <T> T avec(T ligne, String nom, Object valeur) throws ReflectiveOperationException {
        Field champ = ligne.getClass().getDeclaredField(nom);
        champ.setAccessible(true);
        champ.set(ligne, valeur);
        return ligne;
    }

    @Test
    @DisplayName("chaque entité à identifiant simple rend, comme identifiant, la valeur de sa clé primaire")
    void identifiantDeLaClePrimaire() throws ReflectiveOperationException {
        List<EntiteAIdentifiantAttribue<UUID>> parIdentifiant = List.of(new AccesAuPlanJpa(),
                new CompteDePartenaireJpa(), new ConsultationDuPlanPartageJpa(), new DisponibiliteDuPartenaireJpa(),
                new EntenteDePartenariatJpa(), new EssaiDeFormatJpa(), new FactureDePrestataireJpa(),
                new FormatDeFactureJpa(), new GrilleTarifaireJpa(), new InvitationAuPortailJpa(), new MandatJpa(),
                new MessageDeMandatJpa(), new MiseEnVigueurDeFormatJpa(), new PartageDePieceJpa(),
                new PartenaireAuPlanJpa(), new PartenaireJpa(), new PieceDeposeeJpa(), new ResponsableDePartenaireJpa(),
                new ServiceDEntenteJpa(), new ServiceDePartenaireJpa(), new ServiceDeclareJpa(), new SignalementJpa(),
                new TarifJpa(), new TerritoireDePartenaireJpa(), new VersionDePartenaireJpa());
        for (EntiteAIdentifiantAttribue<UUID> ligne : parIdentifiant) {
            assertThat(avec(ligne, "identifiant", UN).getId()).as(ligne.getClass().getSimpleName()).isEqualTo(UN);
        }
        assertThat(avec(new DecisionSurFactureJpa(), "facture", UN).getId()).isEqualTo(UN);
        assertThat(avec(new DecisionSurPieceDeposeeJpa(), "depot", UN).getId()).isEqualTo(UN);
        assertThat(avec(new DecisionSurServiceDeclareJpa(), "service", UN).getId()).isEqualTo(UN);
        assertThat(avec(new RattachementDeServiceDeclareJpa(), "service", UN).getId()).isEqualTo(UN);
        assertThat(avec(new RetraitDAccesAuPlanJpa(), "acces", UN).getId()).isEqualTo(UN);
        assertThat(avec(new RetraitDePartageDePieceJpa(), "partage", UN).getId()).isEqualTo(UN);
        assertThat(avec(new RetraitDePartenaireAuPlanJpa(), "nomination", UN).getId()).isEqualTo(UN);
    }

    @Test
    @DisplayName("une entité à clé composite rend, comme identifiant, sa clé faite de ses composantes")
    void identifiantComposite() throws ReflectiveOperationException {
        LigneDeFactureJpa ligne = avec(avec(new LigneDeFactureJpa(), "facture", UN), "rang", 2);
        TarifDeGrilleJpa inscription = new TarifDeGrilleJpa(new IdentifiantEtablissement("T-H6"), UN, DEUX);
        ReglesDuTypeJpa regles = avec(avec(avec(new ReglesDuTypeJpa(), "etablissement", "T-H6"), "type", UN),
                "version", 3);
        AvisDInvitationAuPortailJpa avis = avec(avec(avec(avec(new AvisDInvitationAuPortailJpa(), "invitation", UN),
                "nature", NatureDAvis.MESSAGE_RECU), "reference", DEUX), "le", LE);

        assertThat(ligne.getId()).isEqualTo(new LigneDeFactureJpa.Cle(UN, 2));
        assertThat(inscription.getId()).isEqualTo(new TarifDeGrilleJpa.Cle(UN, DEUX));
        assertThat(avec(avec(new TarifDeGrilleJpa(), "grille", DEUX), "tarif", UN).getId())
                .isEqualTo(new TarifDeGrilleJpa.Cle(DEUX, UN));
        assertThat(regles.getId()).isEqualTo(new ReglesDuTypeJpa.Cle("T-H6", UN, 3));
        assertThat(avis.getId()).isEqualTo(new AvisDInvitationAuPortailJpa.Cle(UN, NatureDAvis.MESSAGE_RECU, DEUX, LE));
    }

    @Test
    @DisplayName("les clés de la facturation valent par leur facture et leur rang, ou leur grille et leur tarif")
    void clesDeLaFacturation() {
        assertThat(new LigneDeFactureJpa.Cle(UN, 1)).isEqualTo(new LigneDeFactureJpa.Cle(UN, 1))
                .hasSameHashCodeAs(new LigneDeFactureJpa.Cle(UN, 1))
                .isNotEqualTo(new LigneDeFactureJpa.Cle(DEUX, 1))
                .isNotEqualTo(new LigneDeFactureJpa.Cle(UN, 2))
                .isNotEqualTo(new LigneDeFactureJpa.Cle()).isNotEqualTo(UN);
        assertThat(new TarifDeGrilleJpa.Cle(UN, DEUX)).isEqualTo(new TarifDeGrilleJpa.Cle(UN, DEUX))
                .hasSameHashCodeAs(new TarifDeGrilleJpa.Cle(UN, DEUX))
                .isNotEqualTo(new TarifDeGrilleJpa.Cle(DEUX, DEUX))
                .isNotEqualTo(new TarifDeGrilleJpa.Cle(UN, UN))
                .isNotEqualTo(new TarifDeGrilleJpa.Cle()).isNotEqualTo(UN);
    }

    @Test
    @DisplayName("les clés des partenaires valent par toutes leurs composantes")
    void clesDesPartenaires() {
        assertThat(new ReglesDuTypeJpa.Cle("T-H6", UN, 1)).isEqualTo(new ReglesDuTypeJpa.Cle("T-H6", UN, 1))
                .hasSameHashCodeAs(new ReglesDuTypeJpa.Cle("T-H6", UN, 1))
                .isNotEqualTo(new ReglesDuTypeJpa.Cle("T-H7", UN, 1))
                .isNotEqualTo(new ReglesDuTypeJpa.Cle("T-H6", DEUX, 1))
                .isNotEqualTo(new ReglesDuTypeJpa.Cle("T-H6", UN, 2))
                .isNotEqualTo(new ReglesDuTypeJpa.Cle()).isNotEqualTo(UN);
        AvisDInvitationAuPortailJpa.Cle avis = new AvisDInvitationAuPortailJpa.Cle(UN, NatureDAvis.MESSAGE_RECU, DEUX,
                LE);
        assertThat(avis).isEqualTo(new AvisDInvitationAuPortailJpa.Cle(UN, NatureDAvis.MESSAGE_RECU, DEUX, LE))
                .hasSameHashCodeAs(new AvisDInvitationAuPortailJpa.Cle(UN, NatureDAvis.MESSAGE_RECU, DEUX, LE))
                .isNotEqualTo(new AvisDInvitationAuPortailJpa.Cle(DEUX, NatureDAvis.MESSAGE_RECU, DEUX, LE))
                .isNotEqualTo(new AvisDInvitationAuPortailJpa.Cle(UN, NatureDAvis.NOUVELLE_DEMANDE, DEUX, LE))
                .isNotEqualTo(new AvisDInvitationAuPortailJpa.Cle(UN, NatureDAvis.MESSAGE_RECU, UN, LE))
                .isNotEqualTo(new AvisDInvitationAuPortailJpa.Cle(UN, NatureDAvis.MESSAGE_RECU, DEUX,
                        LE.plusSeconds(1)))
                .isNotEqualTo(new AvisDInvitationAuPortailJpa.Cle()).isNotEqualTo(UN);
    }

    private static VersionDesReglesDuType premiere() {
        return VersionDesReglesDuType.premiere(new IdentifiantEtablissement("T-H6"), new IdentifiantValeur(UN),
                ReglesDuTypeDePartenaire.fermees(), new VersionDesReglesDuType.Signature("pil.roy", LE, "Départ"));
    }

    private static ReglesDesTypesRepository refusant(DataIntegrityViolationException refus) {
        ReglesDesTypesRepository publiees = mock(ReglesDesTypesRepository.class);
        when(publiees.saveAndFlush(any())).thenThrow(refus);
        return publiees;
    }

    @Test
    @DisplayName("règles des types : une publication devancée entre la vérification et l'écriture devient le refus "
            + "métier « rechargez »")
    void publicationDevancee() {
        DataIntegrityViolationException unicite =
                new DataIntegrityViolationException("unicité", new SQLException("doublon", "23505"));
        DepotReglesDesTypesJpa depot = new DepotReglesDesTypesJpa(refusant(unicite), JsonMapper.builderWithJackson2Defaults().build());

        assertThatThrownBy(() -> depot.publier(premiere())).isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("rechargez");
    }

    @Test
    @DisplayName("règles des types : un type absent du référentiel remonte le refus d'intégrité tel quel")
    void publicationSansType() {
        DataIntegrityViolationException cleEtrangere =
                new DataIntegrityViolationException("clé étrangère", new SQLException("absente", "23503"));
        DepotReglesDesTypesJpa depot = new DepotReglesDesTypesJpa(refusant(cleEtrangere), JsonMapper.builderWithJackson2Defaults().build());

        assertThatThrownBy(() -> depot.publier(premiere())).isSameAs(cleEtrangere);
    }

    @Test
    @DisplayName("services facturés : un code se rapporte au service offert qui le porte, à défaut à celui dont c'est "
            + "le code externe, sinon à aucun")
    void serviceDuCode() {
        List<LignesDeFacturesRepository.ServiceOffert> offerts = List.of(
                new LignesDeFacturesRepository.ServiceOffert(UN, "AIDE", null),
                new LignesDeFacturesRepository.ServiceOffert(DEUX, "BAIN", "AIDE"));

        assertThat(ServicesFacturesJpa.service("AIDE", offerts)).contains(UN);
        assertThat(ServicesFacturesJpa.service("BAIN", List.of(offerts.getLast()))).contains(DEUX);
        assertThat(ServicesFacturesJpa.service("AIDE", List.of(offerts.getLast()))).contains(DEUX);
        assertThat(ServicesFacturesJpa.service("REPAS", offerts)).isEmpty();
    }
}
