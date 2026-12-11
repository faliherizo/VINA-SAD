package ca.vinaitsolution.telesoin.infrastructure.signature;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.signature.ActeDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.ActeDeSignatureEnConflit;
import ca.vinaitsolution.telesoin.domain.signature.DepotDossiersDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.DocumentSignable;
import ca.vinaitsolution.telesoin.domain.signature.DossierDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.EmpreinteDuContenu;
import ca.vinaitsolution.telesoin.domain.signature.Etape;
import ca.vinaitsolution.telesoin.domain.signature.EtapeDuCircuit;
import ca.vinaitsolution.telesoin.domain.signature.ExigencesDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.Intervenant;
import ca.vinaitsolution.telesoin.domain.signature.Issue;
import ca.vinaitsolution.telesoin.domain.signature.Signataire;
import ca.vinaitsolution.telesoin.domain.signature.TypeDeDocument;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Documents signés, leur circuit figé et leurs actes de signature (Liquibase 087 et 212, ADR-0041, ADR-0173), en
 * ajout seul. Les clés de la base tranchent les courses : une seconde signature du même document, ou deux décisions
 * concurrentes au même ordre du dossier, lèvent {@link ActeDeSignatureEnConflit}.
 */
@Repository
public class DepotDossiersDeSignatureJdbc implements DepotDossiersDeSignature {

    private static final String DOCUMENTS = "select identifiant, etablissement, usager_id, type_document, document, "
            + "auteur, titre, empreinte, regle_version, signature_requise from document_signe ";

    private final JdbcClient jdbc;
    private final DialecteSql dialecte;

    public DepotDossiersDeSignatureJdbc(JdbcClient jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void ouvrir(DossierDeSignature dossier) {
        DossierDeSignature.Signe document = dossier.document();
        ExigencesDeSignature exigences = dossier.regle().exigences();
        try {
            jdbc.sql("insert into document_signe (identifiant, etablissement, usager_id, type_document, document, "
                            + "auteur, titre, empreinte, regle_version, signature_requise) "
                            + "values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")
                    .params(document.identifiant(), document.etablissement().code(), document.usager().valeur(),
                            document.reference().type().code(), document.reference().identifiant(), document.auteur(),
                            document.titre(), document.empreinte().hex(), dossier.regle().version(),
                            exigences.signatureRequise())
                    .update();
        } catch (DuplicateKeyException concurrente) {
            throw new ActeDeSignatureEnConflit("Ce document vient d'être signé : relisez-le.");
        }
        for (EtapeDuCircuit etape : exigences.etapes()) {
            jdbc.sql("insert into etape_de_document_signe (document_signe, etablissement, usager_id, "
                            + EtapesDuCircuitJdbc.COLONNES + ") values (?, ?, ?, ?, ?, ?, ?, ?)")
                    .params(document.identifiant(), document.etablissement().code(), document.usager().valeur(),
                            etape.rang(), etape.nature().name(), etape.groupe().nature().name(), etape.groupe().code(),
                            etape.signaturesRequises())
                    .update();
        }
        consigner(dossier);
    }

    @Override
    @Transactional
    public void consigner(DossierDeSignature dossier) {
        DossierDeSignature.Signe document = dossier.document();
        ActeDeSignature acte = dossier.dernierActe();
        Signataire signataire = acte.signataire();
        try {
            jdbc.sql("insert into acte_de_signature (identifiant, document_signe, etablissement, usager_id, etape, "
                            + "issue, signataire, nom, qualite, libelle_qualite, profession, survenu_le, motif, ordre) "
                            + "values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")
                    .params(acte.identifiant(), document.identifiant(), document.etablissement().code(),
                            document.usager().valeur(), acte.etape().name(), acte.issue().name(),
                            signataire.identifiant(), signataire.nom(), signataire.qualite().code(),
                            signataire.qualite().libelle(), signataire.profession().orElse(null),
                            LocalDateTime.ofInstant(acte.le(), ZoneOffset.UTC), acte.motif().orElse(null),
                            dossier.ordreDuDernierActe())
                    .update();
        } catch (DuplicateKeyException concurrente) {
            throw new ActeDeSignatureEnConflit("Cette étape vient d'être décidée par une autre personne : relisez "
                    + "le document.");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<DossierDeSignature> dossier(IdentifiantEtablissement etablissement,
                                                DocumentSignable.Reference reference) {
        return jdbc.sql(DOCUMENTS + "where etablissement = ? and type_document = ? and document = ?")
                .params(etablissement.code(), reference.type().code(), reference.identifiant())
                .query(this::lire).optional();
    }

    @Override
    @Transactional(readOnly = true)
    public List<DossierDeSignature> enAttente(IdentifiantEtablissement etablissement) {
        // Attend encore : aucun refus, et moins d'actes que la signature de l'auteur et celles que son circuit attend.
        // Le domaine recalcule l'étape ouverte.
        return jdbc.sql(DOCUMENTS + "d where etablissement = ? "
                        + "and not exists (select 1 from acte_de_signature r where r.document_signe = d.identifiant "
                        + "and r.issue = 'REFUSEE') "
                        + "and (select count(*) from acte_de_signature a where a.document_signe = d.identifiant) "
                        + "< 1 + (select coalesce(sum(e.signatures_requises), 0) from etape_de_document_signe e "
                        + "where e.document_signe = d.identifiant)")
                .params(etablissement.code())
                .query(this::lire).list();
    }

    private DossierDeSignature lire(ResultSet ligne, int rang) throws SQLException {
        UUID identifiant = dialecte.lireUuid(ligne, "identifiant");
        DossierDeSignature.Signe document = new DossierDeSignature.Signe(identifiant,
                new DocumentSignable.Reference(new TypeDeDocument(ligne.getString("type_document")),
                        ligne.getString("document")),
                new IdentifiantEtablissement(ligne.getString("etablissement")),
                new IdentifiantUsager(dialecte.lireUuid(ligne, "usager_id")), ligne.getString("auteur"),
                ligne.getString("titre"), new EmpreinteDuContenu(ligne.getString("empreinte")));
        DossierDeSignature.RegleAppliquee regle = new DossierDeSignature.RegleAppliquee(ligne.getInt("regle_version"),
                new ExigencesDeSignature(ligne.getBoolean("signature_requise"), etapes(identifiant)));
        return DossierDeSignature.reconstituer(document, regle, actes(identifiant));
    }

    private List<EtapeDuCircuit> etapes(UUID document) {
        return jdbc.sql("select " + EtapesDuCircuitJdbc.COLONNES + " from etape_de_document_signe "
                        + "where document_signe = ? order by rang")
                .params(document)
                .query(EtapesDuCircuitJdbc::lire).list();
    }

    private List<ActeDeSignature> actes(UUID document) {
        return jdbc.sql("select identifiant, etape, issue, signataire, nom, qualite, libelle_qualite, profession, "
                        + "survenu_le, motif from acte_de_signature where document_signe = ? order by "
                        + "coalesce(ordre, case etape when 'SIGNATURE' then 0 when 'COSIGNATURE' then 1 else 2 end), "
                        + "survenu_le")
                .params(document)
                .query((ligne, rang) -> new ActeDeSignature(dialecte.lireUuid(ligne, "identifiant"),
                        Etape.valueOf(ligne.getString("etape")), Issue.valueOf(ligne.getString("issue")),
                        new Signataire(ligne.getString("signataire"), ligne.getString("nom"),
                                new Intervenant.Role(ligne.getString("qualite"), ligne.getString("libelle_qualite")),
                                Optional.ofNullable(ligne.getString("profession"))),
                        ligne.getObject("survenu_le", LocalDateTime.class).toInstant(ZoneOffset.UTC),
                        Optional.ofNullable(ligne.getString("motif"))))
                .list();
    }
}
