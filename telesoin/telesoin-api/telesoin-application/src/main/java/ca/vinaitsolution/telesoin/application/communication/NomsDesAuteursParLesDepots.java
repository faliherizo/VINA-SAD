package ca.vinaitsolution.telesoin.application.communication;

import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.profil.DepotProfils;
import ca.vinaitsolution.telesoin.domain.profil.ProfilUtilisateur;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Nomme les auteurs à partir de ce que la plateforme sait déjà d'eux, du plus parlant au moins.
 *
 * <p>D'abord le nom que la personne s'est donné dans son profil, puis celui de son compte, puis,
 * pour l'usager qui écrit sous l'identifiant de son dossier, le nom de sa fiche. Un profil jamais
 * renseigné porte l'identifiant pour nom : il ne vaut pas mieux que le compte, et ne le masque donc
 * pas. Tout est lu dans l'établissement du contexte, comme le fil lui-même.
 */
public class NomsDesAuteursParLesDepots implements NomsDesAuteurs {

    private final DepotProfils profils;
    private final DepotComptes comptes;
    private final DepotUsagers usagers;

    public NomsDesAuteursParLesDepots(DepotProfils profils, DepotComptes comptes, DepotUsagers usagers) {
        this.profils = profils;
        this.comptes = comptes;
        this.usagers = usagers;
    }

    @Override
    public Map<String, String> nommer(ContexteAutorisation contexte, Set<String> auteurs) {
        Map<String, String> noms = new HashMap<>(desUsagers(contexte, auteurs));
        noms.putAll(desComptes(contexte, auteurs));
        noms.putAll(desProfils(contexte, auteurs));
        return Map.copyOf(noms);
    }

    private Map<String, String> desProfils(ContexteAutorisation contexte, Set<String> auteurs) {
        return profils.parIdentifiants(auteurs, contexte.etablissement()).stream()
                .filter(profil -> !profil.nomAffichage().equals(profil.identifiantUtilisateur()))
                .collect(Collectors.toMap(ProfilUtilisateur::identifiantUtilisateur,
                        ProfilUtilisateur::nomAffichage, (un, autre) -> un));
    }

    /** Une session porte l'identifiant métier du compte, qui vaut par défaut celui de connexion. */
    private Map<String, String> desComptes(ContexteAutorisation contexte, Set<String> auteurs) {
        Map<String, String> noms = new HashMap<>();
        for (CompteUtilisateur compte : comptes.deLEtablissement(contexte, contexte.etablissement())) {
            List.of(compte.identifiant(), Optional.ofNullable(compte.identifiantMetier()).orElse(""))
                    .stream()
                    .filter(auteurs::contains)
                    .forEach(auteur -> noms.putIfAbsent(auteur, compte.nomAffichage()));
        }
        return noms;
    }

    private Map<String, String> desUsagers(ContexteAutorisation contexte, Set<String> auteurs) {
        List<IdentifiantUsager> identifiants = auteurs.stream()
                .map(NomsDesAuteursParLesDepots::commeUsager)
                .flatMap(Optional::stream)
                .toList();
        if (identifiants.isEmpty()) {
            return Map.of();
        }
        return usagers.parIdentifiants(contexte, identifiants).stream()
                .collect(Collectors.toMap(usager -> usager.identifiant().toString(), Usager::nomAffichage,
                        (un, autre) -> un));
    }

    /** Seul l'usager écrit sous un identifiant de dossier; un identifiant de connexion n'en est pas un. */
    private static Optional<IdentifiantUsager> commeUsager(String auteur) {
        try {
            return Optional.of(new IdentifiantUsager(UUID.fromString(auteur)));
        } catch (IllegalArgumentException pasUnIdentifiantDeDossier) {
            return Optional.empty();
        }
    }
}
