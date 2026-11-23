package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.referentiel.DepotReferentiels;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.Libelles;
import ca.vinaitsolution.telesoin.domain.referentiel.Referentiel;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Adaptateur JPA des référentiels : insère ou met à jour, ne supprime jamais (FONC-T04). */
@Repository
public class DepotReferentielsJpa implements DepotReferentiels {

    static final String FRANCAIS = "fr-CA";
    static final String ANGLAIS = "en-CA";

    private final Repositories.ValeurReferentielRepository lignes;

    public DepotReferentielsJpa(Repositories.ValeurReferentielRepository lignes) {
        this.lignes = lignes;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ValeurDeReferentiel> valeurs(IdentifiantEtablissement etablissement, String type) {
        return lignes.findByEtablissementAndTypeCle(etablissement.code(), type).stream()
                .map(ligne -> versDomaine(etablissement, type, ligne))
                .toList();
    }

    @Override
    @Transactional
    public void enregistrer(Referentiel referentiel) {
        String etablissement = referentiel.etablissement().code();
        String type = referentiel.type().cle();
        Map<UUID, ValeurReferentielJpa> existantes = lignes.findByEtablissementAndTypeCle(etablissement, type)
                .stream().collect(Collectors.toMap(ValeurReferentielJpa::id, Function.identity()));
        for (ValeurDeReferentiel valeur : referentiel.valeurs()) {
            ValeurReferentielJpa ligne = existantes.computeIfAbsent(valeur.id().valeur(),
                    id -> new ValeurReferentielJpa(id, etablissement, type, valeur.code()));
            ligne.actualiser(valeur.parentEventuel().map(IdentifiantValeur::valeur).orElse(null),
                    valeur.ordre(), valeur.active(), valeur.codeExterne(), libelles(valeur.libelles()),
                    valeur.attributs());
            lignes.save(ligne);
        }
        // Écrites tout de suite, non au commit : dans la même transaction, des dépôts JDBC y renvoient par clé
        // étrangère (un identifiant source vers son système, ADR-0065) — un référentiel semé à la première lecture
        // doit exister en base avant eux.
        lignes.flush();
    }

    private static Map<String, String> libelles(Libelles libelles) {
        Map<String, String> parLangue = new HashMap<>();
        parLangue.put(FRANCAIS, libelles.francais());
        if (libelles.anglais() != null) {
            parLangue.put(ANGLAIS, libelles.anglais());
        }
        return parLangue;
    }

    private static ValeurDeReferentiel versDomaine(IdentifiantEtablissement etablissement, String type,
                                                   ValeurReferentielJpa ligne) {
        return new ValeurDeReferentiel(new IdentifiantValeur(ligne.id()), etablissement, type, ligne.code(),
                new Libelles(ligne.libelles().get(FRANCAIS), ligne.libelles().get(ANGLAIS)), ligne.ordre(),
                ligne.actif(), ligne.parentId() == null ? null : new IdentifiantValeur(ligne.parentId()),
                new TreeMap<>(ligne.attributs()), ligne.codeExterne());
    }
}
