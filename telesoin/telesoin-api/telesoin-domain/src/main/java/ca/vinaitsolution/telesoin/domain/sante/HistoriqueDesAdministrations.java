package ca.vinaitsolution.telesoin.domain.sante;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Les administrations consignées au dossier d'un usager, lues avec leurs liens (addenda 1, Q40; ADR-0176) : ce qui est
 * prévu et reste à faire, ce qui a été donné ou non, ce qui a été corrigé par addendum.
 *
 * <p>Rien ne se réécrit. Une prise prévue est <em>réalisée</em> par l'administration qui la documente; une
 * administration erronée est <em>corrigée</em> par un addendum, et reste lisible.
 */
public final class HistoriqueDesAdministrations {

    private static final Comparator<AdministrationDeMedicament> PLUS_RECENTE_D_ABORD = Comparator
            .comparing(AdministrationDeMedicament::moment)
            .thenComparing(administration -> administration.consignation().le())
            .thenComparing(AdministrationDeMedicament::identifiant).reversed();

    private final List<Ligne> lignes;
    private final Map<UUID, Ligne> parIdentifiant;

    private HistoriqueDesAdministrations(List<Ligne> lignes) {
        this.lignes = List.copyOf(lignes);
        this.parIdentifiant = new HashMap<>();
        lignes.forEach(ligne -> parIdentifiant.put(ligne.administration().identifiant(), ligne));
    }

    /** Où en est une administration consignée. */
    public enum Etat {
        /** Une prise prévue que rien n'a encore documentée. */
        A_FAIRE,
        /** Une prise prévue qu'une administration donnée ou non donnée a documentée. */
        REALISEE,
        /** Une prise donnée ou non donnée, qui fait foi. */
        CONSIGNEE,
        /** Corrigée par un addendum : lisible, elle ne fait plus foi. */
        CORRIGEE
    }

    /**
     * Une administration, et ce que les autres en disent.
     *
     * @param realiseePar l'administration qui a documenté cette prise prévue, s'il y en a une
     * @param corrigeePar l'addendum qui la corrige, s'il y en a un
     */
    public record Ligne(AdministrationDeMedicament administration, Optional<UUID> realiseePar,
                        Optional<UUID> corrigeePar) {

        public Etat etat() {
            if (corrigeePar.isPresent()) {
                return Etat.CORRIGEE;
            }
            if (administration.geste().issue().estUnActe()) {
                return Etat.CONSIGNEE;
            }
            return realiseePar.isPresent() ? Etat.REALISEE : Etat.A_FAIRE;
        }
    }

    public static HistoriqueDesAdministrations de(Collection<AdministrationDeMedicament> administrations) {
        Map<UUID, UUID> realisations = new HashMap<>();
        Map<UUID, UUID> corrections = new HashMap<>();
        for (AdministrationDeMedicament administration : administrations) {
            administration.realise().ifPresent(prevue -> realisations.put(prevue, administration.identifiant()));
            administration.addendum().ifPresent(addendum -> corrections.put(addendum.corrige(),
                    administration.identifiant()));
        }
        return new HistoriqueDesAdministrations(administrations.stream().sorted(PLUS_RECENTE_D_ABORD)
                .map(administration -> new Ligne(administration,
                        Optional.ofNullable(realisations.get(administration.identifiant())),
                        Optional.ofNullable(corrections.get(administration.identifiant()))))
                .toList());
    }

    /** Toutes les administrations, la plus récente d'abord, corrigées comprises. */
    public List<Ligne> lignes() {
        return lignes;
    }

    /**
     * La prise prévue qu'une administration va documenter.
     *
     * @throws RegleMetierViolee si elle n'est pas une prise prévue de ce dossier, encore à faire
     */
    public AdministrationDeMedicament exigerRealisable(UUID prevue) {
        Ligne ligne = exigerAuDossier(prevue);
        if (ligne.etat() != Etat.A_FAIRE) {
            throw new RegleMetierViolee("refus.domaine.sante.prise-prevue-deja-documentee",
                    "Cette prise n'est plus à faire : elle est déjà documentée, ou corrigée.");
        }
        return ligne.administration();
    }

    /**
     * L'administration qu'un addendum va corriger. Une prise prévue déjà documentée ne se corrige plus : c'est
     * l'administration qui l'a documentée qu'on corrige.
     *
     * @throws RegleMetierViolee si elle n'est pas au dossier, est déjà corrigée, ou est une prise réalisée
     */
    public AdministrationDeMedicament exigerCorrigeable(UUID corrigee) {
        Ligne ligne = exigerAuDossier(corrigee);
        if (ligne.etat() == Etat.CORRIGEE) {
            throw new RegleMetierViolee("refus.domaine.sante.administration-deja-corrigee",
                    "Cette administration est déjà corrigée : corrigez l'addendum le plus récent.");
        }
        if (ligne.etat() == Etat.REALISEE) {
            throw new RegleMetierViolee("refus.domaine.sante.prise-realisee-se-corrige-par-son-administration",
                    "Cette prise prévue est déjà documentée : corrigez l'administration qui la documente.");
        }
        return ligne.administration();
    }

    private Ligne exigerAuDossier(UUID identifiant) {
        Ligne ligne = parIdentifiant.get(identifiant);
        if (ligne == null) {
            throw new RegleMetierViolee("refus.domaine.sante.administration-hors-du-dossier",
                    "Cette administration n'est pas au dossier de cet usager.");
        }
        return ligne;
    }
}
