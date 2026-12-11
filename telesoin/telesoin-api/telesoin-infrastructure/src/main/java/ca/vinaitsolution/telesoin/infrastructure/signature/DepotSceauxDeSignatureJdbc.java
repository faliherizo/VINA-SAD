package ca.vinaitsolution.telesoin.infrastructure.signature;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.signature.DepotSceauxDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.DossierDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.EmpreinteDuContenu;
import ca.vinaitsolution.telesoin.domain.signature.SceauElectronique;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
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
 * Sceaux électroniques des actes de signature (Liquibase 134, ADR-0093), en ajout seul : ce dépôt n'offre ni
 * modification ni suppression, et la base les refuse hors d'une destruction sur instruction.
 */
@Repository
public class DepotSceauxDeSignatureJdbc implements DepotSceauxDeSignature {

    private final JdbcClient jdbc;
    private final DialecteSql dialecte;

    public DepotSceauxDeSignatureJdbc(JdbcClient jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void apposer(DossierDeSignature dossier, SceauElectronique sceau) {
        DossierDeSignature.Signe document = dossier.document();
        jdbc.sql("insert into sceau_de_signature (acte_de_signature, etablissement, usager_id, fournisseur, empreinte, "
                        + "signature, horodate, scelle_le) values (?, ?, ?, ?, ?, ?, ?, ?)")
                .params(dossier.dernierActe().identifiant(), document.etablissement().code(), document.usager().valeur(),
                        sceau.fournisseur(), sceau.empreinte().hex(), sceau.signature().orElse(null), sceau.horodate(),
                        LocalDateTime.ofInstant(sceau.scelleLe(), ZoneOffset.UTC))
                .update();
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, SceauElectronique> sceaux(IdentifiantEtablissement etablissement, UUID dossier) {
        return jdbc.sql("select s.acte_de_signature, s.fournisseur, s.empreinte, s.signature, s.horodate, s.scelle_le "
                        + "from sceau_de_signature s join acte_de_signature a on a.identifiant = s.acte_de_signature "
                        + "where s.etablissement = ? and a.document_signe = ?")
                .params(etablissement.code(), dossier)
                .query((ligne, rang) -> Map.entry(dialecte.lireUuid(ligne, "acte_de_signature"),
                        new SceauElectronique(ligne.getString("fournisseur"),
                                new EmpreinteDuContenu(ligne.getString("empreinte")),
                                Optional.ofNullable(ligne.getString("signature")), ligne.getBoolean("horodate"),
                                ligne.getObject("scelle_le", LocalDateTime.class).toInstant(ZoneOffset.UTC))))
                .list().stream().collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, Map.Entry::getValue));
    }
}
