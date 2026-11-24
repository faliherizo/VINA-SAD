package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.signature.ActeDeSignatureEnConflit;
import ca.vinaitsolution.telesoin.domain.signature.DepotDossiersDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.DepotReglesDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.DepotSceauxDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.DocumentSignable;
import ca.vinaitsolution.telesoin.domain.signature.DossierDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.EmpreinteDuContenu;
import ca.vinaitsolution.telesoin.domain.signature.Etape;
import ca.vinaitsolution.telesoin.domain.signature.EtatDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.ExigencesDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.Intervenant;
import ca.vinaitsolution.telesoin.domain.signature.RegleDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.ReglesDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.SceauElectronique;
import ca.vinaitsolution.telesoin.domain.signature.TypeDeDocument;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Lot A4 — critère 4.8 du Devis sur la vraie base (Liquibase 087, ADR-0041) : règles et dossiers de
 * signature relus tels qu'écrits; signature et décision concurrentes refusées par les clés; ajout seul.
 */
@DisplayName("Signature des documents cliniques sur PostgreSQL (critère 4.8)")
class SignaturesSurPostgresTest extends SurPostgresReel {

    private static final TypeDeDocument PLAN = new TypeDeDocument("version-de-plan");
    private static final Instant LE = Instant.now().truncatedTo(ChronoUnit.MICROS);
    private static final Intervenant AUTRICE = new Intervenant("inf.pg", "Julie PG",
            List.of(new Intervenant.Role("INTERVENANT", "Intervenant")), Optional.of("Infirmière"));
    private static final Intervenant SUPERVISEUR = new Intervenant("sup.pg", "Marc PG",
            List.of(new Intervenant.Role("SUPERVISION", "Supervision")), Optional.empty());
    private static final Intervenant CHEFFE = new Intervenant("chef.pg", "Ève PG",
            List.of(new Intervenant.Role("PILOTAGE", "Pilotage")), Optional.empty());

    @Autowired private JdbcTemplate jdbc;
    @Autowired private DepotDossiersDeSignature dossiers;
    @Autowired private DepotReglesDeSignature regles;
    @Autowired private DepotSceauxDeSignature sceaux;

    private DossierDeSignature signer(IdentifiantEtablissement ici, String role, String approbateur) {
        DocumentSignable document = new DocumentSignable(new DocumentSignable.Reference(PLAN,
                UUID.randomUUID() + "-v1"), ici, new IdentifiantUsager(UUID.randomUUID()), "inf.pg", "PTI", "contenu");
        DossierDeSignature signe = DossierDeSignature.signer(UUID.randomUUID(), document,
                new DossierDeSignature.RegleAppliquee(1, new ExigencesDeSignature(true, Optional.ofNullable(role),
                        Optional.ofNullable(approbateur))), AUTRICE, LE, UUID.randomUUID());
        dossiers.ouvrir(signe);
        return signe;
    }

    @Test
    @DisplayName("les versions d'une règle se relisent; deux publications au même rang : la seconde est refusée")
    void regles() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        ReglesDeSignature vierges = regles.regles(ici, PLAN);
        RegleDeSignature premiere = vierges.publier(UUID.randomUUID(), LocalDate.of(2026, 11, 19),
                new ExigencesDeSignature(true, Optional.of("SUPERVISION"), Optional.empty()),
                new RegleDeSignature.Publication("admin.pg", LE, "Stagiaires"), LocalDate.of(2026, 11, 19));
        regles.publier(premiere);

        assertThat(regles.regles(ici, PLAN).versions()).containsExactly(premiere);
        assertThat(regles.regles(ici, new TypeDeDocument("fiche-de-formulaire")).versions()).isEmpty();
        assertThat(regles.regles(nouvelEtablissement(), PLAN).versions()).isEmpty();
        RegleDeSignature concurrente = vierges.publier(UUID.randomUUID(), LocalDate.of(2026, 11, 19),
                ExigencesDeSignature.AUCUNE, new RegleDeSignature.Publication("admin.b", LE, "Autre"),
                LocalDate.of(2026, 11, 19));
        assertThatThrownBy(() -> regles.publier(concurrente)).isInstanceOf(RegleMetierViolee.class);
    }

    @Test
    @DisplayName("un dossier se relit tel qu'écrit, et quitte la file une fois approuvé")
    void allerRetour() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        DossierDeSignature signe = signer(ici, "SUPERVISION", "PILOTAGE");
        EmpreinteDuContenu empreinte = EmpreinteDuContenu.de("contenu");
        DossierDeSignature cosigne = signe.cosigner(SUPERVISEUR, empreinte, LE.plusSeconds(60), UUID.randomUUID());
        dossiers.consigner(cosigne);

        DossierDeSignature relu = dossiers.dossier(ici, signe.document().reference()).orElseThrow();
        assertThat(relu.document()).isEqualTo(signe.document());
        assertThat(relu.regle()).isEqualTo(signe.regle());
        assertThat(relu.actes()).isEqualTo(cosigne.actes());
        assertThat(relu.etat()).isEqualTo(EtatDeSignature.EN_ATTENTE_D_APPROBATION);
        assertThat(dossiers.enAttente(ici)).extracting(dossier -> dossier.document().identifiant())
                .containsExactly(signe.document().identifiant());

        dossiers.consigner(relu.approuver(CHEFFE, empreinte, LE.plusSeconds(120), UUID.randomUUID()));
        assertThat(dossiers.enAttente(ici)).isEmpty();
        assertThat(dossiers.dossier(nouvelEtablissement(), signe.document().reference())).isEmpty();
    }

    @Test
    @DisplayName("un refus fait quitter la file; un dossier sans exigence n'y entre pas")
    void file() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        signer(ici, null, null);
        DossierDeSignature attendu = signer(ici, null, "PILOTAGE");
        assertThat(dossiers.enAttente(ici)).hasSize(1);
        dossiers.consigner(attendu.refuser(Etape.APPROBATION, CHEFFE, EmpreinteDuContenu.de("contenu"), LE,
                UUID.randomUUID(), "Hors programme"));
        assertThat(dossiers.enAttente(ici)).isEmpty();
        assertThat(dossiers.dossier(ici, attendu.document().reference()).orElseThrow().dernierActe().motif())
                .contains("Hors programme");
    }

    @Test
    @DisplayName("une seconde signature du même document, ou une seconde décision sur la même étape : conflit")
    void concurrence() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        DossierDeSignature signe = signer(ici, "SUPERVISION", null);
        assertThatThrownBy(() -> dossiers.ouvrir(signe)).isInstanceOf(ActeDeSignatureEnConflit.class);
        EmpreinteDuContenu empreinte = EmpreinteDuContenu.de("contenu");
        dossiers.consigner(signe.cosigner(SUPERVISEUR, empreinte, LE, UUID.randomUUID()));
        assertThatThrownBy(() -> dossiers.consigner(signe.refuser(Etape.COSIGNATURE, SUPERVISEUR, empreinte, LE,
                UUID.randomUUID(), "Trop tard"))).isInstanceOf(ActeDeSignatureEnConflit.class);
    }

    @Test
    @DisplayName("ADR-0093 : le sceau de chaque acte se relit tel qu'écrit, par acte, borné à l'établissement")
    void sceaux() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        DossierDeSignature signe = signer(ici, "SUPERVISION", null);
        SceauElectronique cms = new SceauElectronique("vinasign", signe.document().empreinte(), Optional.of("MIAGCSqG"),
                true, LE);
        sceaux.apposer(signe, cms);
        DossierDeSignature cosigne = signe.cosigner(SUPERVISEUR, EmpreinteDuContenu.de("contenu"), LE,
                UUID.randomUUID());
        dossiers.consigner(cosigne);
        SceauElectronique interne = new SceauElectronique("interne", signe.document().empreinte(), Optional.empty(),
                false, LE);
        sceaux.apposer(cosigne, interne);

        assertThat(sceaux.sceaux(ici, signe.document().identifiant())).containsExactlyInAnyOrderEntriesOf(java.util.Map.of(
                signe.dernierActe().identifiant(), cms, cosigne.dernierActe().identifiant(), interne));
        assertThat(sceaux.sceaux(nouvelEtablissement(), signe.document().identifiant())).isEmpty();
        assertThatThrownBy(() -> jdbc.update("insert into sceau_de_signature (acte_de_signature, etablissement, "
                + "usager_id, fournisseur, empreinte, signature, horodate, scelle_le) values (?, ?, ?, 'interne', ?, "
                + "null, true, now())", UUID.randomUUID(), ici.code(), UUID.randomUUID(), "0".repeat(64)))
                .hasMessageContaining("ck_sceau_de_signature_horodate");
    }

    @Test
    @DisplayName("ajout seul : règles, documents signés et actes refusent modification et suppression")
    void ajoutSeul() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        SignaturesDEssai.peupler(jdbc, ici, UUID.randomUUID(), "pg");
        for (String table : new String[] {"regle_de_signature", "document_signe", "acte_de_signature",
                "sceau_de_signature"}) {
            assertThatThrownBy(() -> jdbc.update("delete from " + table + " where etablissement = ?", ici.code()))
                    .as(table).hasMessageContaining("ajout seul");
            assertThatThrownBy(() -> jdbc.update("update " + table + " set etablissement = etablissement "
                    + "where etablissement = ?", ici.code())).as(table).hasMessageContaining("ajout seul");
        }
        assertThatThrownBy(() -> jdbc.update("insert into regle_de_signature (identifiant, etablissement, type_document, "
                + "version, en_vigueur_le, signature_requise, role_cosignataire, publiee_par, publiee_le, motif) "
                + "values (?, ?, 'fiche-de-formulaire', 1, current_date, false, 'PILOTAGE', 'a', now(), 'm')",
                UUID.randomUUID(), ici.code())).hasMessageContaining("ck_regle_de_signature_suite");
    }
}
