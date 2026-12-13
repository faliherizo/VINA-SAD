package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.tenant.ContactDEtablissement;
import ca.vinaitsolution.telesoin.domain.tenant.ContactsDeLEtablissement;
import ca.vinaitsolution.telesoin.domain.tenant.DepotContacts;
import java.util.List;
import java.util.stream.IntStream;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Contacts de l'organisme par établissement (DYN-SA-01, US-548, Liquibase 198; ADR-0229) : la liste se remplace d'un
 * bloc, dans une transaction, et se relit dans l'ordre de saisie ({@code rang}). La table porte l'établissement : la
 * sécurité au niveau des lignes la cloisonne (ADR-0090), l'export l'emporte et la destruction l'efface sans classement
 * propre.
 */
@Repository
public class DepotContactsJpa implements DepotContacts {

    private final ContactsDEtablissementRepository contacts;

    public DepotContactsJpa(ContactsDEtablissementRepository contacts) {
        this.contacts = contacts;
    }

    @Override
    @Transactional(readOnly = true)
    public ContactsDeLEtablissement de(IdentifiantEtablissement etablissement) {
        return new ContactsDeLEtablissement(etablissement, contacts.findByEtablissementOrderByRangAsc(
                etablissement.code()).stream().map(ContactDEtablissementJpa::versDomaine).toList());
    }

    /** Les anciennes lignes sont retirées et écrites avant les nouvelles, qui reprennent leurs rangs. */
    @Override
    @Transactional
    public void enregistrer(ContactsDeLEtablissement liste) {
        IdentifiantEtablissement etablissement = liste.etablissement();
        contacts.deleteAll(contacts.findByEtablissementOrderByRangAsc(etablissement.code()));
        contacts.flush();
        List<ContactDEtablissement> saisis = liste.contacts();
        contacts.saveAllAndFlush(IntStream.range(0, saisis.size())
                .mapToObj(rang -> ContactDEtablissementJpa.de(etablissement, rang + 1, saisis.get(rang))).toList());
    }
}
