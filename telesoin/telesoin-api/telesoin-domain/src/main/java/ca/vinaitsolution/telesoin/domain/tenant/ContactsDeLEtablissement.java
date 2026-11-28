package ca.vinaitsolution.telesoin.domain.tenant;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.List;
import java.util.Objects;

/**
 * Les contacts de l'organisme pour un établissement (DYN-SA-01, US-548, ADR-0148), dans l'ordre où l'exploitation les
 * a saisis.
 *
 * <p>La liste se remplace d'un bloc : c'est une fiche, que l'exploitation tient à jour quand l'organisme lui écrit
 * qu'un responsable a changé, et non un registre dont chaque ligne aurait son histoire — le journal garde, lui, la
 * trace de chaque mise à jour.
 */
public record ContactsDeLEtablissement(IdentifiantEtablissement etablissement, List<ContactDEtablissement> contacts) {

    /** Assez pour les responsables qu'un contrat nomme, trop peu pour devenir un annuaire du personnel. */
    public static final int AU_PLUS = 10;

    public ContactsDeLEtablissement {
        Objects.requireNonNull(etablissement, "Les contacts sont ceux d'un établissement.");
        contacts = contacts == null ? List.of() : List.copyOf(contacts);
        if (contacts.size() > AU_PLUS) {
            throw new RegleMetierViolee("refus.domaine.tenant.contacts-trop-nombreux",
                    "Un établissement déclare au plus {{maximum}} contacts.", ParametreDeRefus.nombre("maximum", AU_PLUS));
        }
        for (int rang = 0; rang < contacts.size(); rang++) {
            exigerUnique(contacts, rang);
        }
    }

    public static ContactsDeLEtablissement aucun(IdentifiantEtablissement etablissement) {
        return new ContactsDeLEtablissement(etablissement, List.of());
    }

    public boolean estVide() {
        return contacts.isEmpty();
    }

    private static void exigerUnique(List<ContactDEtablissement> contacts, int rang) {
        ContactDEtablissement contact = contacts.get(rang);
        for (int precedent = 0; precedent < rang; precedent++) {
            if (contacts.get(precedent).confonduAvec(contact)) {
                throw new RegleMetierViolee("refus.domaine.tenant.contact-en-double",
                        "« {{courriel}} » est déjà déclaré pour la fonction « {{fonction}} ».",
                        ParametreDeRefus.texte("courriel", contact.courriel()),
                        ParametreDeRefus.texte("fonction", contact.fonction()));
            }
        }
    }
}
