package ca.vinaitsolution.telesoin.infrastructure.signature;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.signature.DepotSignaturesPersonnelles;
import ca.vinaitsolution.telesoin.domain.signature.DocumentSignable;
import ca.vinaitsolution.telesoin.domain.signature.DossierDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.EmpreinteDuContenu;
import ca.vinaitsolution.telesoin.domain.signature.EnveloppeDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.Etape;
import ca.vinaitsolution.telesoin.domain.signature.NiveauDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.PreuveDAuthentification;
import ca.vinaitsolution.telesoin.domain.signature.PreuveDeSignaturePersonnelle;
import ca.vinaitsolution.telesoin.domain.signature.SignaturePersonnelleEnCours;
import ca.vinaitsolution.telesoin.domain.signature.TypeDeDocument;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Les signatures personnelles et leurs preuves (Liquibase 167, ADR-0126). Une signature en cours change d'état
 * jusqu'à sa clôture; une preuve s'ajoute, et la base refuse de la modifier ou de l'effacer hors d'une destruction sur
 * instruction.
 */
@Repository
public class DepotSignaturesPersonnellesJdbc implements DepotSignaturesPersonnelles {

    private static final String COLONNES = "enveloppe, fournisseur, etablissement, usager_id, type_document, document, "
            + "etape, empreinte, intervenant, niveau, methodes, authentifiee_a, etat, ouverte_le, close_le";

    private final JdbcClient jdbc;
    private final DialecteSql dialecte;

    public DepotSignaturesPersonnellesJdbc(JdbcClient jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void ouvrir(SignaturePersonnelleEnCours signature) {
        SignaturePersonnelleEnCours.Demande demande = signature.demande();
        jdbc.sql("insert into signature_personnelle (" + COLONNES + ") values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")
                .params(signature.enveloppe().identifiant(), signature.fournisseur(), signature.etablissement().code(),
                        signature.usager().valeur(), demande.reference().type().code(), demande.reference().identifiant(),
                        demande.etape().name(), demande.empreinte().hex(), demande.intervenant(), demande.niveau().code(),
                        demande.authentification().methodesEnTexte(), utc(demande.authentification().authentifieeA()),
                        signature.etat().name(), utc(signature.ouverteLe()), signature.close().map(this::utc).orElse(null))
                .update();
    }

    @Override
    @Transactional
    public void changer(SignaturePersonnelleEnCours signature) {
        jdbc.sql("update signature_personnelle set etat = ?, close_le = ? where enveloppe = ? and etablissement = ?")
                .params(signature.etat().name(), signature.close().map(this::utc).orElse(null),
                        signature.enveloppe().identifiant(), signature.etablissement().code())
                .update();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<SignaturePersonnelleEnCours> signature(IdentifiantEtablissement etablissement,
                                                           EnveloppeDeSignature enveloppe) {
        return jdbc.sql("select " + COLONNES + " from signature_personnelle where etablissement = ? and enveloppe = ?")
                .params(etablissement.code(), enveloppe.identifiant()).query(this::signature).optional();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<SignaturePersonnelleEnCours> parEnveloppe(EnveloppeDeSignature enveloppe) {
        return jdbc.sql("select " + COLONNES + " from signature_personnelle where enveloppe = ?")
                .params(enveloppe.identifiant()).query(this::signature).optional();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<SignaturePersonnelleEnCours> derniere(IdentifiantEtablissement etablissement,
                                                          DocumentSignable.Reference reference, String intervenant) {
        return jdbc.sql("select " + COLONNES + " from signature_personnelle where etablissement = ? and type_document = ? "
                        + "and document = ? and intervenant = ? order by ouverte_le desc, enveloppe "
                        + dialecte.limiter("1"))
                .params(etablissement.code(), reference.type().code(), reference.identifiant(), intervenant)
                .query(this::signature).optional();
    }

    @Override
    @Transactional
    public void conserver(DossierDeSignature dossier, PreuveDeSignaturePersonnelle preuve) {
        DossierDeSignature.Signe document = dossier.document();
        jdbc.sql("insert into preuve_de_signature_personnelle (acte_de_signature, etablissement, usager_id, fournisseur, "
                        + "enveloppe, signataire_fournisseur, niveau, methodes, authentifiee_a, signee_le) "
                        + "values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")
                .params(dossier.dernierActe().identifiant(), document.etablissement().code(), document.usager().valeur(),
                        preuve.fournisseur(), preuve.enveloppe().identifiant(), preuve.signataire(), preuve.niveau().code(),
                        preuve.authentification().methodesEnTexte(), utc(preuve.authentification().authentifieeA()),
                        utc(preuve.signeeLe()))
                .update();
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, PreuveDeSignaturePersonnelle> preuves(IdentifiantEtablissement etablissement, UUID dossier) {
        return jdbc.sql("select p.acte_de_signature, p.fournisseur, p.enveloppe, p.signataire_fournisseur, p.niveau, "
                        + "p.methodes, p.authentifiee_a, p.signee_le from preuve_de_signature_personnelle p "
                        + "join acte_de_signature a on a.identifiant = p.acte_de_signature "
                        + "where p.etablissement = ? and a.document_signe = ?")
                .params(etablissement.code(), dossier)
                .query((ligne, rang) -> Map.entry(dialecte.lireUuid(ligne, "acte_de_signature"),
                        new PreuveDeSignaturePersonnelle(ligne.getString("fournisseur"),
                                new EnveloppeDeSignature(ligne.getString("enveloppe")),
                                ligne.getString("signataire_fournisseur"), new NiveauDeSignature(ligne.getString("niveau")),
                                PreuveDAuthentification.lue(instant(ligne, "authentifiee_a"), ligne.getString("methodes")),
                                instant(ligne, "signee_le"))))
                .list().stream().collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    private SignaturePersonnelleEnCours signature(ResultSet ligne, int rang) throws SQLException {
        return new SignaturePersonnelleEnCours(new EnveloppeDeSignature(ligne.getString("enveloppe")),
                ligne.getString("fournisseur"), new IdentifiantEtablissement(ligne.getString("etablissement")),
                new IdentifiantUsager(dialecte.lireUuid(ligne, "usager_id")),
                new SignaturePersonnelleEnCours.Demande(new DocumentSignable.Reference(
                        new TypeDeDocument(ligne.getString("type_document")), ligne.getString("document")),
                        Etape.valueOf(ligne.getString("etape")), new EmpreinteDuContenu(ligne.getString("empreinte")),
                        ligne.getString("intervenant"), new NiveauDeSignature(ligne.getString("niveau")),
                        PreuveDAuthentification.lue(instant(ligne, "authentifiee_a"), ligne.getString("methodes"))),
                SignaturePersonnelleEnCours.Etat.valueOf(ligne.getString("etat")), instant(ligne, "ouverte_le"),
                Optional.ofNullable(ligne.getObject("close_le", LocalDateTime.class)).map(le -> le.toInstant(ZoneOffset.UTC)));
    }

    private static Instant instant(ResultSet ligne, String colonne) throws SQLException {
        return ligne.getObject(colonne, LocalDateTime.class).toInstant(ZoneOffset.UTC);
    }

    private LocalDateTime utc(Instant instant) {
        return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
    }
}
