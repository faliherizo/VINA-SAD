package ca.vinaitsolution.telesoin.domain.journal;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.util.stream.Collectors;

/**
 * Entrée de journal scellée (FONC-S02, ADR-0013) : son rang dans la chaîne de l'établissement,
 * l'empreinte de l'entrée qui la précède, et la sienne.
 *
 * <p>L'empreinte couvre chaque champ de l'entrée <em>et</em> l'empreinte précédente : modifier une
 * entrée, en retirer une ou en intercaler une rompt la chaîne à cet endroit, et la vérification le
 * signale.
 */
public record MaillonDuJournal(long rang, EntreeJournal entree, Empreinte precedente,
                               Empreinte empreinte) {

    /*
     * Version de la forme canonique, hachée avec le reste : si un champ s'ajoute un jour, les
     * entrées déjà scellées resteront vérifiables selon la forme de leur époque.
     */
    private static final String VERSION = "1";

    public MaillonDuJournal {
        if (rang < 1) {
            throw new RegleMetierViolee("refus.domaine.journal.rang-entree-scellee-commence",
                    "Le rang d'une entrée scellée commence à un.");
        }
        if (entree == null || precedente == null || empreinte == null) {
            throw new RegleMetierViolee("refus.domaine.journal.entree-scellee-porte-contenu-deux-empreintes",
                    "Une entrée scellée porte son contenu et ses deux empreintes.");
        }
    }

    /** Recalcule l'empreinte depuis le contenu : faux si une seule valeur a changé depuis le scellement. */
    public boolean estIntegre(FonctionDEmpreinte fonction) {
        return fonction.calculer(formeCanonique(rang, entree, precedente)).equals(empreinte);
    }

    public TeteDeChaine commeTete() {
        return new TeteDeChaine(rang, empreinte);
    }

    /*
     * Chaque champ est préfixé de sa longueur : sans cela, « ab » suivi de « c » et « a » suivi de
     * « bc » donneraient la même suite, donc deux entrées différentes la même empreinte.
     */
    static String formeCanonique(long rang, EntreeJournal entree, Empreinte precedente) {
        StringBuilder forme = new StringBuilder();
        champ(forme, VERSION);
        champ(forme, Long.toString(rang));
        champ(forme, entree.identifiant().toString());
        champ(forme, entree.etablissement().code());
        champ(forme, entree.provenanceEventuelle().map(IdentifiantEtablissement::code).orElse(""));
        champ(forme, entree.auteur());
        champ(forme, entree.rolesDeLAuteur().stream().map(Role::name).sorted()
                .collect(Collectors.joining(",")));
        champ(forme, entree.acte().name());
        champ(forme, entree.usagerEventuel().map(IdentifiantUsager::toString).orElse(""));
        champ(forme, entree.survenuA().toString());
        champ(forme, Long.toString(entree.dureeMillisecondes()));
        champ(forme, Boolean.toString(entree.reussi()));
        champ(forme, precedente.valeur());
        // Ajoutée après coup (ADR-0083) et seulement si elle existe : une entrée sans précision garde exactement la
        // forme de son scellement, et la chaîne déjà scellée reste vérifiable.
        entree.precisionEventuelle().ifPresent(precision -> champ(forme, precision));
        return forme.toString();
    }

    private static void champ(StringBuilder forme, String valeur) {
        forme.append(valeur.length()).append(':').append(valeur).append(';');
    }
}
