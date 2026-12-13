--liquibase formatted sql

--changeset telesoin:386-grille-de-prix-usagers
--comment US-630 (ADR-0250) : grille_de_prix_usagers, en ajout seul.
create table grille_de_prix_usagers (
    identifiant uuid primary key,
    etablissement varchar(32) not null references etablissement (code),
    version integer not null,
    modele varchar(16) not null,
    seuil_d_alerte integer not null,
    saisie_le timestamp not null,
    saisie_par varchar(128) not null,
    constraint uq_grille_de_prix_usagers unique (etablissement, version),
    constraint ck_grille_de_prix_usagers_version check (version >= 1),
    constraint ck_grille_de_prix_usagers_modele check (modele in ('UTILISATEURS', 'USAGERS')),
    constraint ck_grille_de_prix_usagers_seuil check (seuil_d_alerte between 50 and 100)
);
comment on table grille_de_prix_usagers is 'Version de la grille de prix des usagers d''un établissement (US-630, ADR-0250) : modèle de licence, seuil d''alerte au volume; en ajout seul, une nouvelle saisie crée la version suivante.';
comment on column grille_de_prix_usagers.identifiant is 'Identifiant de la version.';
comment on column grille_de_prix_usagers.etablissement is 'Établissement facturé (etablissement.code).';
comment on column grille_de_prix_usagers.version is 'Numéro de version de la grille, à partir de 1.';
comment on column grille_de_prix_usagers.modele is 'Modèle de licence du contrat : UTILISATEURS (items 5 à 10) ou USAGERS (items 11 et 12).';
comment on column grille_de_prix_usagers.seuil_d_alerte is 'Pourcentage du volume annuel du bordereau à partir duquel la consommation est signalée (50 à 100).';
comment on column grille_de_prix_usagers.saisie_le is 'Instant de la saisie (UTC).';
comment on column grille_de_prix_usagers.saisie_par is 'Compte de l''exploitation qui a saisi la version.';

--changeset telesoin:386-prix-de-la-grille-usagers
--comment US-630 (ADR-0250) : prix_de_la_grille_usagers, en ajout seul.
create table prix_de_la_grille_usagers (
    identifiant uuid primary key,
    etablissement varchar(32) not null references etablissement (code),
    version integer not null,
    item integer not null,
    annee integer not null,
    cout_unitaire_annuel numeric(14,2) not null,
    volume bigint,
    constraint uq_prix_de_la_grille_usagers unique (etablissement, version, item, annee),
    constraint fk_prix_de_la_grille_usagers_grille foreign key (etablissement, version) references grille_de_prix_usagers (etablissement, version),
    constraint ck_prix_de_la_grille_usagers_item check (item between 5 and 12),
    constraint ck_prix_de_la_grille_usagers_annee check (annee between 1 and 20),
    constraint ck_prix_de_la_grille_usagers_cout check (cout_unitaire_annuel >= 0),
    constraint ck_prix_de_la_grille_usagers_volume check (volume is null or volume >= 0)
);
comment on table prix_de_la_grille_usagers is 'Prix d''un item du bordereau pour une année du contrat, dans une version de la grille (US-630, ADR-0250) : coût unitaire annuel et volume estimé.';
comment on column prix_de_la_grille_usagers.identifiant is 'Identifiant du prix.';
comment on column prix_de_la_grille_usagers.etablissement is 'Établissement facturé (etablissement.code).';
comment on column prix_de_la_grille_usagers.version is 'Version de la grille à laquelle appartient ce prix.';
comment on column prix_de_la_grille_usagers.item is 'Numéro de l''item du bordereau (5 à 12).';
comment on column prix_de_la_grille_usagers.annee is 'Année du contrat (1 à 20), comptée en mois entiers depuis le mois de son début.';
comment on column prix_de_la_grille_usagers.cout_unitaire_annuel is 'Coût unitaire annuel de l''item, en dollars, au centime près.';
comment on column prix_de_la_grille_usagers.volume is 'Volume annuel estimé au bordereau; nul s''il n''y en a pas.';

--changeset telesoin:386-type-de-suivi-d-episode
--comment US-630 (ADR-0250) : type_de_suivi_d_episode, en ajout seul.
create table type_de_suivi_d_episode (
    identifiant uuid primary key,
    etablissement varchar(32) not null references etablissement (code),
    episode_id uuid not null,
    type varchar(16) not null,
    fin_prevue date,
    motif varchar(500),
    auteur varchar(128) not null,
    decidee_le timestamp not null,
    constraint fk_type_de_suivi_d_episode_episode foreign key (episode_id) references episode_suivi (id),
    constraint ck_type_de_suivi_d_episode_type check (type in ('COURT_TERME', 'LONG_TERME'))
);
create index ix_type_de_suivi_d_episode on type_de_suivi_d_episode (etablissement, episode_id, decidee_le);
comment on table type_de_suivi_d_episode is 'Déclaration du type de suivi d''un épisode, court ou long terme (US-630, ADR-0250) : en ajout seul, la dernière fait foi; un épisode sans déclaration est facturé au long terme.';
comment on column type_de_suivi_d_episode.identifiant is 'Identifiant de la déclaration.';
comment on column type_de_suivi_d_episode.etablissement is 'Établissement de l''épisode (etablissement.code).';
comment on column type_de_suivi_d_episode.episode_id is 'Épisode de suivi classé (episode_suivi.id).';
comment on column type_de_suivi_d_episode.type is 'COURT_TERME ou LONG_TERME.';
comment on column type_de_suivi_d_episode.fin_prevue is 'Fin prévue du suivi, d''où le type se déduit; nulle si le type est déclaré sans elle.';
comment on column type_de_suivi_d_episode.motif is 'Motif d''une reclassification ou d''un type contraire à la fin prévue.';
comment on column type_de_suivi_d_episode.auteur is 'Compte qui a déclaré le type.';
comment on column type_de_suivi_d_episode.decidee_le is 'Instant de la déclaration (UTC).';

--changeset telesoin:386-releve-mensuel-clos
--comment US-630 (ADR-0250) : releve_mensuel_clos, en ajout seul.
create table releve_mensuel_clos (
    identifiant uuid primary key,
    etablissement varchar(32) not null references etablissement (code),
    mois varchar(7) not null,
    modele varchar(16) not null,
    annee_du_contrat integer not null,
    version_de_la_grille integer not null,
    actifs_au_debut integer not null,
    nouveaux integer not null,
    termines integer not null,
    actifs_a_la_fin integer not null,
    bascules_en_long_terme integer not null,
    ct_facturables integer not null,
    ct_cout_unitaire_annuel numeric(14,2) not null,
    ct_montant numeric(14,2) not null,
    ct_cumul_usagers_mois bigint not null,
    ct_volume_annuel bigint,
    ct_consommation bigint,
    ct_ecart_au_prorata bigint,
    ct_alerte boolean not null,
    lt_facturables integer not null,
    lt_cout_unitaire_annuel numeric(14,2) not null,
    lt_montant numeric(14,2) not null,
    lt_cumul_usagers_mois bigint not null,
    lt_volume_annuel bigint,
    lt_consommation bigint,
    lt_ecart_au_prorata bigint,
    lt_alerte boolean not null,
    montant_total numeric(14,2) not null,
    version_du_sel integer not null,
    empreinte varchar(64) not null,
    clos_le timestamp not null,
    clos_par varchar(128) not null,
    constraint uq_releve_mensuel_clos unique (etablissement, mois),
    constraint ck_releve_mensuel_clos_modele check (modele in ('UTILISATEURS', 'USAGERS'))
);
comment on table releve_mensuel_clos is 'Relevé mensuel clos des usagers facturés d''un établissement (US-630, ADR-0250) : totaux figés par une empreinte, jamais réécrits; les corrections passent par des avoirs.';
comment on column releve_mensuel_clos.identifiant is 'Identifiant du relevé clos.';
comment on column releve_mensuel_clos.etablissement is 'Établissement facturé (etablissement.code).';
comment on column releve_mensuel_clos.mois is 'Mois facturé, AAAA-MM.';
comment on column releve_mensuel_clos.modele is 'Modèle de licence au moment de la clôture.';
comment on column releve_mensuel_clos.annee_du_contrat is 'Année du contrat à laquelle appartient le mois.';
comment on column releve_mensuel_clos.version_de_la_grille is 'Version de la grille de prix appliquée.';
comment on column releve_mensuel_clos.actifs_au_debut is 'Usagers dont le suivi était ouvert le premier jour du mois.';
comment on column releve_mensuel_clos.nouveaux is 'Usagers dont le suivi a commencé dans le mois.';
comment on column releve_mensuel_clos.termines is 'Usagers dont le suivi s''est terminé dans le mois.';
comment on column releve_mensuel_clos.actifs_a_la_fin is 'Usagers dont le suivi était ouvert le dernier jour du mois.';
comment on column releve_mensuel_clos.bascules_en_long_terme is 'Usagers facturés au long terme parce que leur court terme a dépassé trois mois.';
comment on column releve_mensuel_clos.ct_facturables is 'Usagers facturables au court terme (item 12).';
comment on column releve_mensuel_clos.ct_cout_unitaire_annuel is 'Coût unitaire annuel appliqué au court terme (item 12).';
comment on column releve_mensuel_clos.ct_montant is 'Montant du mois au court terme (item 12) : coût annuel × facturables ÷ 12, arrondi au centime.';
comment on column releve_mensuel_clos.ct_cumul_usagers_mois is 'Usagers-mois cumulés au court terme (item 12) depuis le début de l''année du contrat, ce mois compris.';
comment on column releve_mensuel_clos.ct_volume_annuel is 'Volume annuel du bordereau au court terme (item 12); nul s''il n''y en a pas.';
comment on column releve_mensuel_clos.ct_consommation is 'Consommation du volume annuel au court terme (item 12), en pour cent.';
comment on column releve_mensuel_clos.ct_ecart_au_prorata is 'Écart des usagers-mois cumulés au court terme (item 12) au prorata du volume annuel.';
comment on column releve_mensuel_clos.ct_alerte is 'Vrai si la consommation au court terme (item 12) atteint le seuil d''alerte de la grille.';
comment on column releve_mensuel_clos.lt_facturables is 'Usagers facturables au long terme (item 11).';
comment on column releve_mensuel_clos.lt_cout_unitaire_annuel is 'Coût unitaire annuel appliqué au long terme (item 11).';
comment on column releve_mensuel_clos.lt_montant is 'Montant du mois au long terme (item 11) : coût annuel × facturables ÷ 12, arrondi au centime.';
comment on column releve_mensuel_clos.lt_cumul_usagers_mois is 'Usagers-mois cumulés au long terme (item 11) depuis le début de l''année du contrat, ce mois compris.';
comment on column releve_mensuel_clos.lt_volume_annuel is 'Volume annuel du bordereau au long terme (item 11); nul s''il n''y en a pas.';
comment on column releve_mensuel_clos.lt_consommation is 'Consommation du volume annuel au long terme (item 11), en pour cent.';
comment on column releve_mensuel_clos.lt_ecart_au_prorata is 'Écart des usagers-mois cumulés au long terme (item 11) au prorata du volume annuel.';
comment on column releve_mensuel_clos.lt_alerte is 'Vrai si la consommation au long terme (item 11) atteint le seuil d''alerte de la grille.';
comment on column releve_mensuel_clos.montant_total is 'Montant total du mois, avant avoirs.';
comment on column releve_mensuel_clos.version_du_sel is 'Version du sel de pseudonymisation des lignes (ADR-0101).';
comment on column releve_mensuel_clos.empreinte is 'Empreinte SHA-256 des totaux et des lignes, qui révèle toute réécriture du mois clos.';
comment on column releve_mensuel_clos.clos_le is 'Instant de la clôture (UTC).';
comment on column releve_mensuel_clos.clos_par is 'Compte de l''exploitation qui a clos le mois.';

--changeset telesoin:386-ligne-de-releve-clos
--comment US-630 (ADR-0250) : ligne_de_releve_clos, en ajout seul.
create table ligne_de_releve_clos (
    identifiant uuid primary key,
    etablissement varchar(32) not null references etablissement (code),
    mois varchar(7) not null,
    rang integer not null,
    pseudonyme varchar(16) not null,
    type varchar(16) not null,
    bascule_en_long_terme boolean not null,
    constraint uq_ligne_de_releve_clos unique (etablissement, mois, rang),
    constraint fk_ligne_de_releve_clos_releve foreign key (etablissement, mois) references releve_mensuel_clos (etablissement, mois),
    constraint ck_ligne_de_releve_clos_type check (type in ('COURT_TERME', 'LONG_TERME'))
);
comment on table ligne_de_releve_clos is 'Ligne pseudonymisée d''un relevé mensuel clos (US-630, ADR-0250) : un usager facturé, son type de suivi; visible de l''établissement seul.';
comment on column ligne_de_releve_clos.identifiant is 'Identifiant de la ligne.';
comment on column ligne_de_releve_clos.etablissement is 'Établissement facturé (etablissement.code).';
comment on column ligne_de_releve_clos.mois is 'Mois du relevé, AAAA-MM.';
comment on column ligne_de_releve_clos.rang is 'Rang de la ligne dans le relevé, à partir de 1.';
comment on column ligne_de_releve_clos.pseudonyme is 'Pseudonyme de l''usager propre à la facturation, sous le sel de l''établissement.';
comment on column ligne_de_releve_clos.type is 'COURT_TERME ou LONG_TERME.';
comment on column ligne_de_releve_clos.bascule_en_long_terme is 'Vrai si l''usager est au long terme parce que son court terme a dépassé trois mois.';

--changeset telesoin:386-avoir-de-facturation
--comment US-630 (ADR-0250) : avoir_de_facturation, en ajout seul.
create table avoir_de_facturation (
    identifiant uuid primary key,
    etablissement varchar(32) not null references etablissement (code),
    mois_corrige varchar(7) not null,
    numero integer not null,
    montant numeric(14,2) not null,
    motif varchar(500) not null,
    emis_le timestamp not null,
    emis_par varchar(128) not null,
    constraint uq_avoir_de_facturation unique (etablissement, mois_corrige, numero),
    constraint fk_avoir_de_facturation_releve foreign key (etablissement, mois_corrige) references releve_mensuel_clos (etablissement, mois),
    constraint ck_avoir_de_facturation_montant check (montant > 0)
);
comment on table avoir_de_facturation is 'Avoir émis sur un mois clos (US-630, ADR-0250) : en ajout seul; le total des avoirs d''un mois ne dépasse pas son montant.';
comment on column avoir_de_facturation.identifiant is 'Identifiant de l''avoir.';
comment on column avoir_de_facturation.etablissement is 'Établissement facturé (etablissement.code).';
comment on column avoir_de_facturation.mois_corrige is 'Mois clos corrigé, AAAA-MM.';
comment on column avoir_de_facturation.numero is 'Numéro de l''avoir dans le mois, à partir de 1.';
comment on column avoir_de_facturation.montant is 'Montant crédité, au centime près.';
comment on column avoir_de_facturation.motif is 'Motif de l''avoir.';
comment on column avoir_de_facturation.emis_le is 'Instant de l''émission (UTC).';
comment on column avoir_de_facturation.emis_par is 'Compte de l''exploitation qui a émis l''avoir.';

--changeset telesoin:386-facturation-des-usagers-postgres dbms:postgresql
--comment US-630 : tables cloisonnées par établissement (ADR-0090).
select telesoin_cloisonner('grille_de_prix_usagers');
select telesoin_cloisonner('prix_de_la_grille_usagers');
select telesoin_cloisonner('type_de_suivi_d_episode');
select telesoin_cloisonner('releve_mensuel_clos');
select telesoin_cloisonner('ligne_de_releve_clos');
select telesoin_cloisonner('avoir_de_facturation');
