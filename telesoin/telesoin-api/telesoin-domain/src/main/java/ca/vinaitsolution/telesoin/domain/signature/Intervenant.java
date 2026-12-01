package ca.vinaitsolution.telesoin.domain.signature;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * La personne qui signe, cosigne, approuve ou refuse, telle qu'on la lit au moment de l'acte : son
 * compte, son nom, les rôles d'établissement qu'elle tient, et la profession qu'elle déclare (ADR-0041).
 *
 * @param roles      rôles actifs tenus au moment de l'acte (rôles de départ et rôles personnalisés)
 * @param profession libellé de la profession déclarée au profil, à titre de renseignement seulement
 * @param equipes    équipes dont la personne est membre au moment de l'acte (circuit par groupes, ADR-0173)
 */
public record Intervenant(String identifiant, String nom, List<Role> roles, Optional<String> profession,
                          List<Equipe> equipes) {

    /** Un rôle d'établissement : son code, qui décide, et son libellé, qui se montre. */
    public record Role(String code, String libelle) {

        public Role {
            if (code == null || code.isBlank() || libelle == null || libelle.isBlank()) {
                throw new RegleMetierViolee("refus.domaine.signature.role-porte-code-libelle",
                        "Un rôle porte son code et son libellé.");
            }
        }
    }

    /** Une équipe de la structure organisationnelle : son identifiant, qui décide, et son libellé, qui se montre. */
    public record Equipe(String identifiant, String libelle) {

        public Equipe {
            if (identifiant == null || identifiant.isBlank() || libelle == null || libelle.isBlank()) {
                throw new RegleMetierViolee("refus.domaine.signature.circuit.equipe-incomplete",
                        "Une équipe porte son identifiant et son libellé.");
            }
        }
    }

    /** La personne telle qu'on la lit sans ses équipes : aucune étape confiée à une équipe ne lui revient. */
    public Intervenant(String identifiant, String nom, List<Role> roles, Optional<String> profession) {
        this(identifiant, nom, roles, profession, List.of());
    }

    public Intervenant {
        if (identifiant == null || identifiant.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.signature.intervenant-qui-signe-doit-etre-identifie",
                    "L'intervenant qui signe doit être identifié.");
        }
        nom = nom == null || nom.isBlank() ? identifiant : nom.strip();
        roles = List.copyOf(Objects.requireNonNullElse(roles, List.of()));
        profession = Objects.requireNonNullElse(profession, Optional.<String>empty()).filter(texte -> !texte.isBlank());
        equipes = List.copyOf(Objects.requireNonNullElse(equipes, List.of()));
    }

    /** L'équipe de cet identifiant, si la personne en est membre. */
    public Optional<Equipe> equipe(String identifiantDEquipe) {
        return equipes.stream().filter(equipe -> equipe.identifiant().equals(identifiantDEquipe)).findFirst();
    }

    /** Le rôle de ce code, si la personne le tient. */
    public Optional<Role> role(String code) {
        return roles.stream().filter(role -> role.code().equals(code)).findFirst();
    }

    /** Ce que la personne est au moment de signer son propre document : tous ses rôles. */
    Signataire commeAuteur() {
        if (roles.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.signature.document-signe-sous-role-etablissement-vous-tenez",
                    "Un document se signe sous un rôle de l'établissement : vous n'en tenez aucun.");
        }
        Role qualite = new Role(String.join(",", roles.stream().map(Role::code).toList()),
                String.join(", ", roles.stream().map(Role::libelle).toList()));
        return new Signataire(identifiant, nom, qualite, profession);
    }

    /** Ce que la personne est quand elle agit au titre du rôle exigé. */
    Signataire auTitreDe(Role role) {
        return new Signataire(identifiant, nom, role, profession);
    }
}
