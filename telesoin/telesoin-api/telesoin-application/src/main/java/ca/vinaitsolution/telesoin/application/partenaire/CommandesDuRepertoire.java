package ca.vinaitsolution.telesoin.application.partenaire;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Ce que l'écran du répertoire envoie pour inscrire ou modifier un partenaire, ou lui ajouter une entente. */
public final class CommandesDuRepertoire {

    private CommandesDuRepertoire() {
    }

    public record CommandeResponsable(String nom, String fonction, String telephone, String courriel) {
    }

    /**
     * La fiche saisie.
     *
     * @param statut {@code ACTIF} ou {@code SUSPENDU}; actif si rien n'est dit
     */
    public record CommandeFiche(String nom, UUID type, String adresse, String telephone, String courriel,
                                List<String> territoires, List<UUID> services, Integer capacite,
                                List<CommandeResponsable> responsables, String statut, String motif) {
    }

    public record CommandeEntente(String reference, List<UUID> services, LocalDate debut, LocalDate fin) {
    }
}
