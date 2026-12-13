--liquibase formatted sql

-- ---------------------------------------------------------------------------------------------------------------------
-- 387 — Pendant SQL Server de la 386 (PostgreSQL) : facturation des usagers court et long terme (US-630, ADR-0250). La
-- Security Policy les cloisonne d'elle-même (270-cloisonnement-en-dernier, runAlways) : elles ont une colonne etablissement.
-- ---------------------------------------------------------------------------------------------------------------------

--changeset telesoin:387-grille-de-prix-usagers dbms:mssql splitStatements:false
create table grille_de_prix_usagers (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    version int not null,
    modele nvarchar(16) not null,
    seuil_d_alerte int not null,
    saisie_le datetime2(6) not null,
    saisie_par nvarchar(128) not null,
    constraint grille_de_prix_usagers_pkey primary key (identifiant),
    constraint uq_grille_de_prix_usagers unique (etablissement, version),
    constraint ck_grille_de_prix_usagers_version check (version >= 1),
    constraint ck_grille_de_prix_usagers_modele check (modele in ('UTILISATEURS', 'USAGERS')),
    constraint ck_grille_de_prix_usagers_seuil check (seuil_d_alerte between 50 and 100),
    constraint grille_de_prix_usagers_etablissement_fkey foreign key (etablissement) references etablissement (code)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Version de la grille de prix des usagers d''un établissement (US-630, ADR-0250) : modèle de licence, seuil d''alerte au volume; en ajout seul, une nouvelle saisie crée la version suivante.', N'SCHEMA', N'dbo', N'TABLE', N'grille_de_prix_usagers';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la version.', N'SCHEMA', N'dbo', N'TABLE', N'grille_de_prix_usagers', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement facturé (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'grille_de_prix_usagers', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Numéro de version de la grille, à partir de 1.', N'SCHEMA', N'dbo', N'TABLE', N'grille_de_prix_usagers', N'COLUMN', N'version';
exec sys.sp_addextendedproperty N'MS_Description', N'Modèle de licence du contrat : UTILISATEURS (items 5 à 10) ou USAGERS (items 11 et 12).', N'SCHEMA', N'dbo', N'TABLE', N'grille_de_prix_usagers', N'COLUMN', N'modele';
exec sys.sp_addextendedproperty N'MS_Description', N'Pourcentage du volume annuel du bordereau à partir duquel la consommation est signalée (50 à 100).', N'SCHEMA', N'dbo', N'TABLE', N'grille_de_prix_usagers', N'COLUMN', N'seuil_d_alerte';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la saisie (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'grille_de_prix_usagers', N'COLUMN', N'saisie_le';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte de l''exploitation qui a saisi la version.', N'SCHEMA', N'dbo', N'TABLE', N'grille_de_prix_usagers', N'COLUMN', N'saisie_par';
--rollback drop table grille_de_prix_usagers;

--changeset telesoin:387-prix-de-la-grille-usagers dbms:mssql splitStatements:false
create table prix_de_la_grille_usagers (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    version int not null,
    item int not null,
    annee int not null,
    cout_unitaire_annuel decimal(14,2) not null,
    volume bigint null,
    constraint prix_de_la_grille_usagers_pkey primary key (identifiant),
    constraint uq_prix_de_la_grille_usagers unique (etablissement, version, item, annee),
    constraint fk_prix_de_la_grille_usagers_grille foreign key (etablissement, version) references grille_de_prix_usagers (etablissement, version),
    constraint ck_prix_de_la_grille_usagers_item check (item between 5 and 12),
    constraint ck_prix_de_la_grille_usagers_annee check (annee between 1 and 20),
    constraint ck_prix_de_la_grille_usagers_cout check (cout_unitaire_annuel >= 0),
    constraint ck_prix_de_la_grille_usagers_volume check (volume is null or volume >= 0),
    constraint prix_de_la_grille_usagers_etablissement_fkey foreign key (etablissement) references etablissement (code)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Prix d''un item du bordereau pour une année du contrat, dans une version de la grille (US-630, ADR-0250) : coût unitaire annuel et volume estimé.', N'SCHEMA', N'dbo', N'TABLE', N'prix_de_la_grille_usagers';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant du prix.', N'SCHEMA', N'dbo', N'TABLE', N'prix_de_la_grille_usagers', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement facturé (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'prix_de_la_grille_usagers', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Version de la grille à laquelle appartient ce prix.', N'SCHEMA', N'dbo', N'TABLE', N'prix_de_la_grille_usagers', N'COLUMN', N'version';
exec sys.sp_addextendedproperty N'MS_Description', N'Numéro de l''item du bordereau (5 à 12).', N'SCHEMA', N'dbo', N'TABLE', N'prix_de_la_grille_usagers', N'COLUMN', N'item';
exec sys.sp_addextendedproperty N'MS_Description', N'Année du contrat (1 à 20), comptée en mois entiers depuis le mois de son début.', N'SCHEMA', N'dbo', N'TABLE', N'prix_de_la_grille_usagers', N'COLUMN', N'annee';
exec sys.sp_addextendedproperty N'MS_Description', N'Coût unitaire annuel de l''item, en dollars, au centime près.', N'SCHEMA', N'dbo', N'TABLE', N'prix_de_la_grille_usagers', N'COLUMN', N'cout_unitaire_annuel';
exec sys.sp_addextendedproperty N'MS_Description', N'Volume annuel estimé au bordereau; nul s''il n''y en a pas.', N'SCHEMA', N'dbo', N'TABLE', N'prix_de_la_grille_usagers', N'COLUMN', N'volume';
--rollback drop table prix_de_la_grille_usagers;

--changeset telesoin:387-type-de-suivi-d-episode dbms:mssql splitStatements:false
create table type_de_suivi_d_episode (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    episode_id uniqueidentifier not null,
    type nvarchar(16) not null,
    fin_prevue date null,
    motif nvarchar(500) null,
    auteur nvarchar(128) not null,
    decidee_le datetime2(6) not null,
    constraint type_de_suivi_d_episode_pkey primary key (identifiant),
    constraint fk_type_de_suivi_d_episode_episode foreign key (episode_id) references episode_suivi (id),
    constraint ck_type_de_suivi_d_episode_type check (type in ('COURT_TERME', 'LONG_TERME')),
    constraint type_de_suivi_d_episode_etablissement_fkey foreign key (etablissement) references etablissement (code)
);
create index ix_type_de_suivi_d_episode on type_de_suivi_d_episode (etablissement, episode_id, decidee_le);
exec sys.sp_addextendedproperty N'MS_Description', N'Déclaration du type de suivi d''un épisode, court ou long terme (US-630, ADR-0250) : en ajout seul, la dernière fait foi; un épisode sans déclaration est facturé au long terme.', N'SCHEMA', N'dbo', N'TABLE', N'type_de_suivi_d_episode';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la déclaration.', N'SCHEMA', N'dbo', N'TABLE', N'type_de_suivi_d_episode', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement de l''épisode (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'type_de_suivi_d_episode', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Épisode de suivi classé (episode_suivi.id).', N'SCHEMA', N'dbo', N'TABLE', N'type_de_suivi_d_episode', N'COLUMN', N'episode_id';
exec sys.sp_addextendedproperty N'MS_Description', N'COURT_TERME ou LONG_TERME.', N'SCHEMA', N'dbo', N'TABLE', N'type_de_suivi_d_episode', N'COLUMN', N'type';
exec sys.sp_addextendedproperty N'MS_Description', N'Fin prévue du suivi, d''où le type se déduit; nulle si le type est déclaré sans elle.', N'SCHEMA', N'dbo', N'TABLE', N'type_de_suivi_d_episode', N'COLUMN', N'fin_prevue';
exec sys.sp_addextendedproperty N'MS_Description', N'Motif d''une reclassification ou d''un type contraire à la fin prévue.', N'SCHEMA', N'dbo', N'TABLE', N'type_de_suivi_d_episode', N'COLUMN', N'motif';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a déclaré le type.', N'SCHEMA', N'dbo', N'TABLE', N'type_de_suivi_d_episode', N'COLUMN', N'auteur';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la déclaration (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'type_de_suivi_d_episode', N'COLUMN', N'decidee_le';
--rollback drop table type_de_suivi_d_episode;

--changeset telesoin:387-releve-mensuel-clos dbms:mssql splitStatements:false
create table releve_mensuel_clos (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    mois varchar(7) not null,
    modele nvarchar(16) not null,
    annee_du_contrat int not null,
    version_de_la_grille int not null,
    actifs_au_debut int not null,
    nouveaux int not null,
    termines int not null,
    actifs_a_la_fin int not null,
    bascules_en_long_terme int not null,
    ct_facturables int not null,
    ct_cout_unitaire_annuel decimal(14,2) not null,
    ct_montant decimal(14,2) not null,
    ct_cumul_usagers_mois bigint not null,
    ct_volume_annuel bigint null,
    ct_consommation bigint null,
    ct_ecart_au_prorata bigint null,
    ct_alerte bit not null,
    lt_facturables int not null,
    lt_cout_unitaire_annuel decimal(14,2) not null,
    lt_montant decimal(14,2) not null,
    lt_cumul_usagers_mois bigint not null,
    lt_volume_annuel bigint null,
    lt_consommation bigint null,
    lt_ecart_au_prorata bigint null,
    lt_alerte bit not null,
    montant_total decimal(14,2) not null,
    version_du_sel int not null,
    empreinte varchar(64) not null,
    clos_le datetime2(6) not null,
    clos_par nvarchar(128) not null,
    constraint releve_mensuel_clos_pkey primary key (identifiant),
    constraint uq_releve_mensuel_clos unique (etablissement, mois),
    constraint ck_releve_mensuel_clos_modele check (modele in ('UTILISATEURS', 'USAGERS')),
    constraint releve_mensuel_clos_etablissement_fkey foreign key (etablissement) references etablissement (code)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Relevé mensuel clos des usagers facturés d''un établissement (US-630, ADR-0250) : totaux figés par une empreinte, jamais réécrits; les corrections passent par des avoirs.', N'SCHEMA', N'dbo', N'TABLE', N'releve_mensuel_clos';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant du relevé clos.', N'SCHEMA', N'dbo', N'TABLE', N'releve_mensuel_clos', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement facturé (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'releve_mensuel_clos', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Mois facturé, AAAA-MM.', N'SCHEMA', N'dbo', N'TABLE', N'releve_mensuel_clos', N'COLUMN', N'mois';
exec sys.sp_addextendedproperty N'MS_Description', N'Modèle de licence au moment de la clôture.', N'SCHEMA', N'dbo', N'TABLE', N'releve_mensuel_clos', N'COLUMN', N'modele';
exec sys.sp_addextendedproperty N'MS_Description', N'Année du contrat à laquelle appartient le mois.', N'SCHEMA', N'dbo', N'TABLE', N'releve_mensuel_clos', N'COLUMN', N'annee_du_contrat';
exec sys.sp_addextendedproperty N'MS_Description', N'Version de la grille de prix appliquée.', N'SCHEMA', N'dbo', N'TABLE', N'releve_mensuel_clos', N'COLUMN', N'version_de_la_grille';
exec sys.sp_addextendedproperty N'MS_Description', N'Usagers dont le suivi était ouvert le premier jour du mois.', N'SCHEMA', N'dbo', N'TABLE', N'releve_mensuel_clos', N'COLUMN', N'actifs_au_debut';
exec sys.sp_addextendedproperty N'MS_Description', N'Usagers dont le suivi a commencé dans le mois.', N'SCHEMA', N'dbo', N'TABLE', N'releve_mensuel_clos', N'COLUMN', N'nouveaux';
exec sys.sp_addextendedproperty N'MS_Description', N'Usagers dont le suivi s''est terminé dans le mois.', N'SCHEMA', N'dbo', N'TABLE', N'releve_mensuel_clos', N'COLUMN', N'termines';
exec sys.sp_addextendedproperty N'MS_Description', N'Usagers dont le suivi était ouvert le dernier jour du mois.', N'SCHEMA', N'dbo', N'TABLE', N'releve_mensuel_clos', N'COLUMN', N'actifs_a_la_fin';
exec sys.sp_addextendedproperty N'MS_Description', N'Usagers facturés au long terme parce que leur court terme a dépassé trois mois.', N'SCHEMA', N'dbo', N'TABLE', N'releve_mensuel_clos', N'COLUMN', N'bascules_en_long_terme';
exec sys.sp_addextendedproperty N'MS_Description', N'Usagers facturables au court terme (item 12).', N'SCHEMA', N'dbo', N'TABLE', N'releve_mensuel_clos', N'COLUMN', N'ct_facturables';
exec sys.sp_addextendedproperty N'MS_Description', N'Coût unitaire annuel appliqué au court terme (item 12).', N'SCHEMA', N'dbo', N'TABLE', N'releve_mensuel_clos', N'COLUMN', N'ct_cout_unitaire_annuel';
exec sys.sp_addextendedproperty N'MS_Description', N'Montant du mois au court terme (item 12) : coût annuel × facturables ÷ 12, arrondi au centime.', N'SCHEMA', N'dbo', N'TABLE', N'releve_mensuel_clos', N'COLUMN', N'ct_montant';
exec sys.sp_addextendedproperty N'MS_Description', N'Usagers-mois cumulés au court terme (item 12) depuis le début de l''année du contrat, ce mois compris.', N'SCHEMA', N'dbo', N'TABLE', N'releve_mensuel_clos', N'COLUMN', N'ct_cumul_usagers_mois';
exec sys.sp_addextendedproperty N'MS_Description', N'Volume annuel du bordereau au court terme (item 12); nul s''il n''y en a pas.', N'SCHEMA', N'dbo', N'TABLE', N'releve_mensuel_clos', N'COLUMN', N'ct_volume_annuel';
exec sys.sp_addextendedproperty N'MS_Description', N'Consommation du volume annuel au court terme (item 12), en pour cent.', N'SCHEMA', N'dbo', N'TABLE', N'releve_mensuel_clos', N'COLUMN', N'ct_consommation';
exec sys.sp_addextendedproperty N'MS_Description', N'Écart des usagers-mois cumulés au court terme (item 12) au prorata du volume annuel.', N'SCHEMA', N'dbo', N'TABLE', N'releve_mensuel_clos', N'COLUMN', N'ct_ecart_au_prorata';
exec sys.sp_addextendedproperty N'MS_Description', N'Vrai si la consommation au court terme (item 12) atteint le seuil d''alerte de la grille.', N'SCHEMA', N'dbo', N'TABLE', N'releve_mensuel_clos', N'COLUMN', N'ct_alerte';
exec sys.sp_addextendedproperty N'MS_Description', N'Usagers facturables au long terme (item 11).', N'SCHEMA', N'dbo', N'TABLE', N'releve_mensuel_clos', N'COLUMN', N'lt_facturables';
exec sys.sp_addextendedproperty N'MS_Description', N'Coût unitaire annuel appliqué au long terme (item 11).', N'SCHEMA', N'dbo', N'TABLE', N'releve_mensuel_clos', N'COLUMN', N'lt_cout_unitaire_annuel';
exec sys.sp_addextendedproperty N'MS_Description', N'Montant du mois au long terme (item 11) : coût annuel × facturables ÷ 12, arrondi au centime.', N'SCHEMA', N'dbo', N'TABLE', N'releve_mensuel_clos', N'COLUMN', N'lt_montant';
exec sys.sp_addextendedproperty N'MS_Description', N'Usagers-mois cumulés au long terme (item 11) depuis le début de l''année du contrat, ce mois compris.', N'SCHEMA', N'dbo', N'TABLE', N'releve_mensuel_clos', N'COLUMN', N'lt_cumul_usagers_mois';
exec sys.sp_addextendedproperty N'MS_Description', N'Volume annuel du bordereau au long terme (item 11); nul s''il n''y en a pas.', N'SCHEMA', N'dbo', N'TABLE', N'releve_mensuel_clos', N'COLUMN', N'lt_volume_annuel';
exec sys.sp_addextendedproperty N'MS_Description', N'Consommation du volume annuel au long terme (item 11), en pour cent.', N'SCHEMA', N'dbo', N'TABLE', N'releve_mensuel_clos', N'COLUMN', N'lt_consommation';
exec sys.sp_addextendedproperty N'MS_Description', N'Écart des usagers-mois cumulés au long terme (item 11) au prorata du volume annuel.', N'SCHEMA', N'dbo', N'TABLE', N'releve_mensuel_clos', N'COLUMN', N'lt_ecart_au_prorata';
exec sys.sp_addextendedproperty N'MS_Description', N'Vrai si la consommation au long terme (item 11) atteint le seuil d''alerte de la grille.', N'SCHEMA', N'dbo', N'TABLE', N'releve_mensuel_clos', N'COLUMN', N'lt_alerte';
exec sys.sp_addextendedproperty N'MS_Description', N'Montant total du mois, avant avoirs.', N'SCHEMA', N'dbo', N'TABLE', N'releve_mensuel_clos', N'COLUMN', N'montant_total';
exec sys.sp_addextendedproperty N'MS_Description', N'Version du sel de pseudonymisation des lignes (ADR-0101).', N'SCHEMA', N'dbo', N'TABLE', N'releve_mensuel_clos', N'COLUMN', N'version_du_sel';
exec sys.sp_addextendedproperty N'MS_Description', N'Empreinte SHA-256 des totaux et des lignes, qui révèle toute réécriture du mois clos.', N'SCHEMA', N'dbo', N'TABLE', N'releve_mensuel_clos', N'COLUMN', N'empreinte';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la clôture (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'releve_mensuel_clos', N'COLUMN', N'clos_le';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte de l''exploitation qui a clos le mois.', N'SCHEMA', N'dbo', N'TABLE', N'releve_mensuel_clos', N'COLUMN', N'clos_par';
--rollback drop table releve_mensuel_clos;

--changeset telesoin:387-ligne-de-releve-clos dbms:mssql splitStatements:false
create table ligne_de_releve_clos (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    mois varchar(7) not null,
    rang int not null,
    pseudonyme varchar(16) not null,
    type nvarchar(16) not null,
    bascule_en_long_terme bit not null,
    constraint ligne_de_releve_clos_pkey primary key (identifiant),
    constraint uq_ligne_de_releve_clos unique (etablissement, mois, rang),
    constraint fk_ligne_de_releve_clos_releve foreign key (etablissement, mois) references releve_mensuel_clos (etablissement, mois),
    constraint ck_ligne_de_releve_clos_type check (type in ('COURT_TERME', 'LONG_TERME')),
    constraint ligne_de_releve_clos_etablissement_fkey foreign key (etablissement) references etablissement (code)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Ligne pseudonymisée d''un relevé mensuel clos (US-630, ADR-0250) : un usager facturé, son type de suivi; visible de l''établissement seul.', N'SCHEMA', N'dbo', N'TABLE', N'ligne_de_releve_clos';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la ligne.', N'SCHEMA', N'dbo', N'TABLE', N'ligne_de_releve_clos', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement facturé (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'ligne_de_releve_clos', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Mois du relevé, AAAA-MM.', N'SCHEMA', N'dbo', N'TABLE', N'ligne_de_releve_clos', N'COLUMN', N'mois';
exec sys.sp_addextendedproperty N'MS_Description', N'Rang de la ligne dans le relevé, à partir de 1.', N'SCHEMA', N'dbo', N'TABLE', N'ligne_de_releve_clos', N'COLUMN', N'rang';
exec sys.sp_addextendedproperty N'MS_Description', N'Pseudonyme de l''usager propre à la facturation, sous le sel de l''établissement.', N'SCHEMA', N'dbo', N'TABLE', N'ligne_de_releve_clos', N'COLUMN', N'pseudonyme';
exec sys.sp_addextendedproperty N'MS_Description', N'COURT_TERME ou LONG_TERME.', N'SCHEMA', N'dbo', N'TABLE', N'ligne_de_releve_clos', N'COLUMN', N'type';
exec sys.sp_addextendedproperty N'MS_Description', N'Vrai si l''usager est au long terme parce que son court terme a dépassé trois mois.', N'SCHEMA', N'dbo', N'TABLE', N'ligne_de_releve_clos', N'COLUMN', N'bascule_en_long_terme';
--rollback drop table ligne_de_releve_clos;

--changeset telesoin:387-avoir-de-facturation dbms:mssql splitStatements:false
create table avoir_de_facturation (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    mois_corrige varchar(7) not null,
    numero int not null,
    montant decimal(14,2) not null,
    motif nvarchar(500) not null,
    emis_le datetime2(6) not null,
    emis_par nvarchar(128) not null,
    constraint avoir_de_facturation_pkey primary key (identifiant),
    constraint uq_avoir_de_facturation unique (etablissement, mois_corrige, numero),
    constraint fk_avoir_de_facturation_releve foreign key (etablissement, mois_corrige) references releve_mensuel_clos (etablissement, mois),
    constraint ck_avoir_de_facturation_montant check (montant > 0),
    constraint avoir_de_facturation_etablissement_fkey foreign key (etablissement) references etablissement (code)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Avoir émis sur un mois clos (US-630, ADR-0250) : en ajout seul; le total des avoirs d''un mois ne dépasse pas son montant.', N'SCHEMA', N'dbo', N'TABLE', N'avoir_de_facturation';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de l''avoir.', N'SCHEMA', N'dbo', N'TABLE', N'avoir_de_facturation', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement facturé (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'avoir_de_facturation', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Mois clos corrigé, AAAA-MM.', N'SCHEMA', N'dbo', N'TABLE', N'avoir_de_facturation', N'COLUMN', N'mois_corrige';
exec sys.sp_addextendedproperty N'MS_Description', N'Numéro de l''avoir dans le mois, à partir de 1.', N'SCHEMA', N'dbo', N'TABLE', N'avoir_de_facturation', N'COLUMN', N'numero';
exec sys.sp_addextendedproperty N'MS_Description', N'Montant crédité, au centime près.', N'SCHEMA', N'dbo', N'TABLE', N'avoir_de_facturation', N'COLUMN', N'montant';
exec sys.sp_addextendedproperty N'MS_Description', N'Motif de l''avoir.', N'SCHEMA', N'dbo', N'TABLE', N'avoir_de_facturation', N'COLUMN', N'motif';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de l''émission (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'avoir_de_facturation', N'COLUMN', N'emis_le';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte de l''exploitation qui a émis l''avoir.', N'SCHEMA', N'dbo', N'TABLE', N'avoir_de_facturation', N'COLUMN', N'emis_par';
--rollback drop table avoir_de_facturation;
