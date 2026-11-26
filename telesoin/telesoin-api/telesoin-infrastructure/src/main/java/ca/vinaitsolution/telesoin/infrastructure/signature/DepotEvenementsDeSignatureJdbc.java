package ca.vinaitsolution.telesoin.infrastructure.signature;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.signature.DepotEvenementsDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.EvenementDeSignatureRecu;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Le journal des événements reçus des fournisseurs de signature (Liquibase 167, ADR-0126), en ajout seul : la clé
 * (fournisseur, identifiant) fait d'une seconde livraison un non-événement, sans erreur.
 */
@Repository
public class DepotEvenementsDeSignatureJdbc implements DepotEvenementsDeSignature {

    private final JdbcClient jdbc;

    public DepotEvenementsDeSignatureJdbc(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public boolean consigner(EvenementDeSignatureRecu evenement, Optional<IdentifiantEtablissement> etablissement) {
        boolean deja = jdbc.sql("select count(*) from evenement_de_signature_recu where fournisseur = ? and identifiant = ?")
                .params(evenement.fournisseur(), evenement.identifiant()).query(Integer.class).single() > 0;
        if (deja) {
            return false;
        }
        jdbc.sql("insert into evenement_de_signature_recu (fournisseur, identifiant, type, enveloppe, etablissement, "
                        + "recu_le) values (?, ?, ?, ?, ?, ?)")
                .params(evenement.fournisseur(), evenement.identifiant(), evenement.type(),
                        evenement.enveloppe().identifiant(), etablissement.map(IdentifiantEtablissement::code).orElse(null),
                        LocalDateTime.ofInstant(evenement.recuLe(), ZoneOffset.UTC))
                .update();
        return true;
    }
}
