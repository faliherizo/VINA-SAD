package ca.vinaitsolution.telesoin.domain.demarrage;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Rapport d'un import de démarrage (critère 19.13, ADR-0128) : les comptes, chaque ligne refusée avec son numéro et sa
 * raison, et chaque rapprochement à trancher avec les champs qui divergent.
 *
 * <p>Il ne cite ni le NAM ni l'identité lue : le numéro de ligne renvoie au fichier, que l'établissement détient, et la
 * fiche rapprochée se désigne par son identifiant. Le rapport ne garde ainsi aucun renseignement que le registre ne
 * garde pas déjà, et part avec l'usager à une destruction ciblée.
 *
 * @param simulation vrai : rien n'a été écrit, les issues disent ce que l'exécution ferait
 */
public record RapportDeDemarrage(UUID identifiant, IdentifiantEtablissement etablissement, String auteur, Instant le,
                                 String nomFichier, String empreinte, boolean simulation, List<Ligne> lignes) {

    /** Une ligne du rapport; {@code usager} désigne la fiche créée ou rapprochée, s'il y en a une. */
    public record Ligne(int numero, IssueDeLigne issue, IssueDuSuivi suivi, IdentifiantUsager usager, String raison,
                        List<String> ecarts) {

        public Ligne {
            Objects.requireNonNull(issue);
            Objects.requireNonNull(suivi);
            ecarts = ecarts == null ? List.of() : List.copyOf(ecarts);
        }
    }

    /** Les comptes d'un rapport, tels que la liste des imports les montre sans relire chaque ligne. */
    public record Comptes(int lues, int nouveaux, int existants, int aTrancher, int refusees, int suivisOuverts,
                          int suivisDejaOuverts) {
    }

    public RapportDeDemarrage {
        Objects.requireNonNull(identifiant);
        Objects.requireNonNull(etablissement);
        lignes = List.copyOf(lignes);
    }

    public Comptes comptes() {
        return new Comptes(lignes.size(), nombre(IssueDeLigne.NOUVEL_USAGER), nombre(IssueDeLigne.USAGER_EXISTANT),
                nombre(IssueDeLigne.A_TRANCHER), nombre(IssueDeLigne.REFUSEE), nombre(IssueDuSuivi.OUVERTURE),
                nombre(IssueDuSuivi.DEJA_OUVERT));
    }

    private int nombre(IssueDeLigne issue) {
        return (int) lignes.stream().filter(ligne -> ligne.issue() == issue).count();
    }

    private int nombre(IssueDuSuivi suivi) {
        return (int) lignes.stream().filter(ligne -> ligne.suivi() == suivi).count();
    }

    /** Ligne du rapport tirée du contrôle, avec la fiche qui en résulte. */
    public static Ligne ligne(LigneControlee controlee, IdentifiantUsager usager) {
        return new Ligne(controlee.numero(), controlee.issue(), controlee.suivi(), usager, controlee.raison(),
                controlee.ecarts());
    }
}
