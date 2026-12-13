package ca.vinaitsolution.telesoin.infrastructure.persistance;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.domain.consentement.DeclarationDeConsentement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.signature.DocumentSignable;
import ca.vinaitsolution.telesoin.domain.signature.DossierDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.ExigencesDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.Intervenant;
import ca.vinaitsolution.telesoin.domain.signature.RegleDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.ReglesDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.TypeDeDocument;
import ca.vinaitsolution.telesoin.domain.tournee.AttestationDeSignatureHorsLigne;
import ca.vinaitsolution.telesoin.domain.tournee.SignatureHorsLigne;
import ca.vinaitsolution.telesoin.domain.usager.ConsigneDeSecurite;
import ca.vinaitsolution.telesoin.domain.usager.ContenuDeLaFiche;
import ca.vinaitsolution.telesoin.domain.usager.FicheUsager;
import jakarta.persistence.EntityManager;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;

/**
 * Les chemins d'erreur des dépôts JPA du lot h-3 (US-609-h3, ADR-0229) que les SGBD ne provoquent pas à la demande :
 * seul un refus d'index unique devient un refus métier, une clé étrangère manquante remonte telle quelle; une
 * écriture concurrente entre la lecture et l'écriture conditionnelle devient le même refus que la version dépassée.
 * Les refus d'unicité eux-mêmes sont éprouvés sur les deux SGBD par les suites de contrat.
 */
@DisplayName("Dépôts JPA du dossier usager et de la signature : refus autres que l'unicité, concurrence")
class DepotsDuDossierUsagerEtDeLaSignatureJpaTest {

    private static final Instant LE = Instant.parse("2026-12-01T14:00:00Z");
    private static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("T-H3");
    private static final IdentifiantUsager USAGER = new IdentifiantUsager(UUID.randomUUID());
    private static final IdentifiantValeur VALEUR = new IdentifiantValeur(UUID.randomUUID());
    private static final DataIntegrityViolationException CLE_ETRANGERE =
            new DataIntegrityViolationException("clé étrangère", new SQLException("absente", "23503"));
    private static final OptimisticLockingFailureException CONCURRENTE =
            new OptimisticLockingFailureException("aucune ligne changée");

    private static FicheUsager.Revision revision(FicheUsager fiche, String numero) {
        return fiche.reviser(fiche.version(), new ContenuDeLaFiche(Optional.of(numero), Optional.empty(),
                        Optional.empty(), List.of(), List.of(), List.of()), valeur -> "libellé", "inf.roy", LE)
                .orElseThrow();
    }

    private static DepotFichesUsagerJpa fiches(FichesUsagerRepository repository) {
        return new DepotFichesUsagerJpa(repository, mock(AdressesDesFichesRepository.class),
                mock(PersonnesRessourcesDesFichesRepository.class), mock(IdentifiantsSourcesDesFichesRepository.class),
                mock(DepotHistoriqueDeLaFicheJpa.class), mock(EntityManager.class));
    }

    @Test
    @DisplayName("fiche : une création qui cite un usager absent remonte le refus d'intégrité")
    void ficheSansUsager() {
        FichesUsagerRepository repository = mock(FichesUsagerRepository.class);
        when(repository.saveAndFlush(any())).thenThrow(CLE_ETRANGERE);

        assertThatThrownBy(() -> fiches(repository).enregistrer(revision(FicheUsager.vierge(USAGER, ICI), "D-1")))
                .isSameAs(CLE_ETRANGERE);
    }

    @Test
    @DisplayName("fiche : une révision devancée entre la lecture et l'écriture est refusée comme modifiée entre-temps")
    void ficheRevisionDevancee() {
        FicheUsager.Revision premiere = revision(FicheUsager.vierge(USAGER, ICI), "D-1");
        FichesUsagerRepository repository = mock(FichesUsagerRepository.class);
        when(repository.findByUsagerIdAndEtablissement(USAGER.valeur(), ICI.code()))
                .thenReturn(Optional.of(FicheUsagerJpa.de(premiere.fiche())));
        when(repository.saveAndFlush(any())).thenThrow(CONCURRENTE);

        assertThatThrownBy(() -> fiches(repository).enregistrer(revision(premiere.fiche(), "D-2")))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("modifiée par quelqu");
    }

    @Test
    @DisplayName("consigne : un retrait devancé entre la lecture et l'écriture est refusé comme déjà retirée")
    void consigneRetraitDevance() {
        ConsigneDeSecurite consigne = new ConsigneDeSecurite(UUID.randomUUID(), USAGER, ICI, VALEUR, "Escalier",
                LocalDate.of(2026, 12, 1), Optional.empty(), "inf.roy", LE, Optional.empty());
        ConsignesDeSecuriteRepository repository = mock(ConsignesDeSecuriteRepository.class);
        when(repository.findByIdentifiantAndEtablissement(consigne.identifiant(), ICI.code()))
                .thenReturn(Optional.of(ConsigneDeSecuriteJpa.de(consigne)));
        when(repository.saveAndFlush(any())).thenThrow(CONCURRENTE);

        assertThatThrownBy(() -> new DepotConsignesDeSecuriteJpa(repository)
                .retirer(consigne.retirer("Rampe posée", "inf.roy", LE)))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("déjà retirée");
    }

    @Test
    @DisplayName("consentement : une déclaration qui cite un usager absent remonte le refus d'intégrité")
    void declarationSansUsager() {
        DeclarationsDeConsentementRepository repository = mock(DeclarationsDeConsentementRepository.class);
        when(repository.saveAndFlush(any())).thenThrow(CLE_ETRANGERE);
        DeclarationDeConsentement declaration = new DeclarationDeConsentement(UUID.randomUUID(), ICI, USAGER, VALEUR,
                1, DeclarationDeConsentement.Nature.ACCORD, new DeclarationDeConsentement.Preuve(LE, "inf.roy",
                VALEUR, "v1", null));

        assertThatThrownBy(() -> new DepotDeclarationsDeConsentementJpa(repository).ajouter(declaration))
                .isSameAs(CLE_ETRANGERE);
    }

    @Test
    @DisplayName("attestation hors ligne : un refus d'intégrité autre que l'unicité remonte tel quel")
    void attestationRefuseeAutrement() {
        AttestationsDeSignatureHorsLigneRepository repository = mock(AttestationsDeSignatureHorsLigneRepository.class);
        when(repository.saveAndFlush(any())).thenThrow(CLE_ETRANGERE);
        AttestationDeSignatureHorsLigne attestation = new AttestationDeSignatureHorsLigne(UUID.randomUUID(), ICI,
                USAGER, UUID.randomUUID(), UUID.randomUUID(), SignatureHorsLigne.de("inf.roy", LE, "ab".repeat(32)),
                LE);

        assertThatThrownBy(() -> new DepotAttestationsDeSignatureHorsLigneJpa(repository).conserver(attestation))
                .isSameAs(CLE_ETRANGERE);
    }

    @Test
    @DisplayName("règle de signature : une publication qui cite un établissement absent remonte le refus d'intégrité")
    void regleSansEtablissement() {
        ReglesDeSignatureRepository repository = mock(ReglesDeSignatureRepository.class);
        when(repository.saveAndFlush(any())).thenThrow(CLE_ETRANGERE);
        TypeDeDocument plan = new TypeDeDocument("version-de-plan");
        RegleDeSignature regle = ReglesDeSignature.de(ICI, plan, List.of()).publier(UUID.randomUUID(),
                LocalDate.of(2026, 12, 1), ExigencesDeSignature.AUCUNE,
                new RegleDeSignature.Publication("admin", LE, "Première"), LocalDate.of(2026, 12, 1));

        assertThatThrownBy(() -> new DepotReglesDeSignatureJpa(repository,
                mock(EtapesDesReglesDeSignatureRepository.class)).publier(regle)).isSameAs(CLE_ETRANGERE);
    }

    @Test
    @DisplayName("dossier de signature : ouvrir ou consigner sur un refus autre que l'unicité le remonte tel quel")
    void dossierRefuseAutrement() {
        Intervenant autrice = new Intervenant("inf.roy", "Julie Roy",
                List.of(new Intervenant.Role("INTERVENANT", "Intervenant")), Optional.empty());
        DossierDeSignature dossier = DossierDeSignature.signer(UUID.randomUUID(), new DocumentSignable(
                        new DocumentSignable.Reference(new TypeDeDocument("version-de-plan"), UUID.randomUUID() + "-v1"),
                        ICI, USAGER, "inf.roy", "PTI", "contenu"),
                new DossierDeSignature.RegleAppliquee(1, ExigencesDeSignature.AUCUNE), autrice, LE, UUID.randomUUID());
        DocumentsSignesRepository documents = mock(DocumentsSignesRepository.class);
        when(documents.saveAndFlush(any())).thenThrow(CLE_ETRANGERE);
        ActesDeSignatureRepository actes = mock(ActesDeSignatureRepository.class);
        when(actes.saveAndFlush(any())).thenThrow(CLE_ETRANGERE);
        DepotDossiersDeSignatureJpa depot = new DepotDossiersDeSignatureJpa(documents,
                mock(EtapesDesDocumentsSignesRepository.class), actes);

        assertThatThrownBy(() -> depot.ouvrir(dossier)).isSameAs(CLE_ETRANGERE);
        assertThatThrownBy(() -> depot.consigner(dossier)).isSameAs(CLE_ETRANGERE);
    }
}
