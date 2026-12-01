package ca.vinaitsolution.telesoin.domain.documentation;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.util.List;

/**
 * Une section du mode d'emploi : un titre, à qui elle s'adresse, et ce qu'elle explique.
 *
 * <p>Le corpus d'aide est une donnée du domaine, non un contenu d'écran. Il l'était : le mode
 * d'emploi vivait dans le composant qui l'affiche. Tant que rien d'autre ne le lisait, cela tenait ;
 * dès qu'un guide automatisé a dû répondre à partir de lui, deux corpus se seraient formés — celui
 * qu'on lit et celui qui répond — et rien n'aurait signalé leur divergence. La seule chose qu'on
 * aurait remarquée est un guide affirmant des choses que l'aide ne dit plus.
 *
 * @param titre       ce que la section apprend à faire
 * @param pourQui     le métier auquel elle s'adresse, en clair
 * @param roles       habilitations qui l'ouvrent ; vide signifie « tout le monde »
 * @param contenu     le texte de la section, déjà rédigé pour être lu
 */
public record SectionDAide(String titre, String pourQui, List<Role> roles, String contenu) {

    public SectionDAide {
        if (titre == null || titre.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.documentation.section-aide-porte-titre",
                    "Une section d'aide porte un titre.");
        }
        if (contenu == null || contenu.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.documentation.section-aide-sans-contenu-aide-personne",
                    "Une section d'aide sans contenu n'aide personne.");
        }
        roles = roles == null ? List.of() : List.copyOf(roles);
    }

    /**
     * La section s'adresse-t-elle à ce métier ?
     *
     * <p>Une section sans rôle s'adresse à tout le monde — c'est le cas des questions courantes.
     * Les écarter faute de rôle déclaré priverait chacun de ce qui vaut pour tous.
     */
    public boolean concerne(Role role) {
        return roles.isEmpty() || roles.contains(role);
    }
}
