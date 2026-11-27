package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.tenant.ContactDEtablissement;
import ca.vinaitsolution.telesoin.domain.tenant.ContactsDeLEtablissement;
import ca.vinaitsolution.telesoin.domain.tenant.DepotContacts;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Contacts de l'organisme par établissement (DYN-SA-01, US-548, Liquibase 198) : la liste se remplace d'un bloc, dans
 * une transaction, et se relit dans l'ordre de saisie ({@code rang}). La table porte l'établissement : la sécurité au
 * niveau des lignes la cloisonne (ADR-0090), l'export l'emporte et la destruction l'efface sans classement propre.
 */
@Repository
public class DepotContactsJdbc implements DepotContacts {

    private final JdbcClient jdbc;

    public DepotContactsJdbc(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional(readOnly = true)
    public ContactsDeLEtablissement de(IdentifiantEtablissement etablissement) {
        List<ContactDEtablissement> contacts = jdbc.sql("""
                        select fonction, nom, courriel, telephone from contact_etablissement
                        where etablissement = ? order by rang
                        """)
                .param(etablissement.code())
                .query((ligne, rang) -> new ContactDEtablissement(ligne.getString("fonction"), ligne.getString("nom"),
                        ligne.getString("courriel"), ligne.getString("telephone")))
                .list();
        return new ContactsDeLEtablissement(etablissement, contacts);
    }

    @Override
    @Transactional
    public void enregistrer(ContactsDeLEtablissement contacts) {
        String code = contacts.etablissement().code();
        jdbc.sql("delete from contact_etablissement where etablissement = ?").param(code).update();
        List<ContactDEtablissement> liste = contacts.contacts();
        for (int rang = 0; rang < liste.size(); rang++) {
            ContactDEtablissement contact = liste.get(rang);
            jdbc.sql("""
                            insert into contact_etablissement (etablissement, rang, fonction, nom, courriel, telephone)
                            values (?, ?, ?, ?, ?, ?)
                            """)
                    .params(code, rang + 1, contact.fonction(), contact.nom(), contact.courriel(), contact.telephone())
                    .update();
        }
    }
}
