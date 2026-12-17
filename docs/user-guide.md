# Using Campaign Workbench

Approved behavior is in the [product specification](product-specification.md); formal evidence and limits are in [verification](verification.md). Earlier detailed instructions are preserved in the [historical usage record](history/usage-2026-10-24.md), where controls or formats may differ from the current application.

## Library

Use **Manage campaign** to register a campaign folder and configure source rules. The shared header selects the campaign. Independent Markdown files remain authoritative; the app never rewrites them. Explicit source refresh captures later file changes; a failed refresh retains the previous readable capture.

The catalogue combines captured Markdown and saved cards. The saved card takes precedence. Search includes incomplete entries; the compact type control narrows results. Classification, readiness and identity conflicts remain visible. Catalogue and reader scroll separately on laptop and stack on narrow screens.

Select a document to use its full Markdown reader or optional Card view. Details exposes provenance, validation, conflicts and Source availability. **Edit in Write** reuses or creates the associated card. **Refresh Markdown** refreshes the capture; **Reload catalogue** checks saved state; **Reload selected document** explicitly recovers stale reading. Associated document links open the saved card and its headings; unsafe, conflicting or stale targets require explicit recovery rather than silently choosing different content.

After editing a Markdown file outside the app, choose **Refresh Markdown** in Library. Select the associated card and open **Review changes**. The comparison shows changed fields, removals and any sessions using that card. Expand long text to read both versions. If both sides changed, review all differences before choosing.

- **Update from Markdown** replaces the title, type, summary, quote, tags, back text and document body on the same saved card. Artwork, Details image, statistics and original metadata remain. Linked sessions follow the saved card. Independent shared and historical copies stay unchanged.
- **Keep my card** acknowledges the captured file while preserving the saved card. A later external edit will appear again after refresh.
- **Cancel** leaves the decision open. If the saved card or capture changes during review, reload the selected document and review again.

Choose the current session explicitly. The route carries it between workspaces; changing campaign clears it. With no destination, **Add to session…** asks you to select or create one. Add saves pending workspace changes first and links the whole card to that session. Switching session cannot redirect an in-flight request. Existing members show **In session** and offer **View in Prepare**. Inspection alone never adds material or changes the Play arrangement.

## Write

### Changing or deleting a linked card

Changing a Scene to another type in Write or through **Update from Markdown** may remove outgoing Scene links or clear the active Scene. Review the affected sessions before confirming. The former active Scene returns to Session Cards. Other placements, incoming links, item notes and history are preserved. Cancelling leaves the saved version unchanged. In Write, restore the previous type or use **Retry save** to reconsider the change.

Use **More writing actions → Delete card** to delete the saved card and discard local edits. If linked sessions exist, a second confirmation lists the affected sessions, item and note counts, links and active Scenes. Confirming removes those items and their notes from every linked session. Removing a card from just one session is a separate action in Prepare. Shared copies, historical records, session-level notes and external files remain. Markdown on disk can be imported again. If dependencies change during review, review them again before retrying.

### Editing a card

Write saves changes automatically. **Saving**, **Saved** and **Save failed** describe persistence. Existing Markdown status metadata travels with the document and requires no action in Write. Historical approvals remain available in recovery.

Create and edit cards with independent **Document / Card** editing tabs. The supporting panel has **Preview / Library** modes and one hide/show control; Preview independently chooses Card or Document. Reference results use available panel height and scroll independently from the editor.

**Card back text** is separately authored plain text with line breaks, independent of the summary and Markdown body. Open **Check physical card fit** in Preview to inspect static front/back text layouts. Fit warnings identify text that needs shortening or characters unavailable in the card font. You can still save and export oversized cards within the existing export safety limits; adding a new session card requires the front title and quote to fit. Long back text is allowed and continues in Details. Fit feedback is cleared while the current text is being checked.

Saved back text appears in linked sessions and travels with Markdown export. Use **Flip to back / Flip to front** on any full card, including Library references, Writing recovery and every Play location. Flipping is temporary and does not select, move or activate the card. Content, selection, reopened views and location changes restore the front; unrelated saves leave the side being read alone. Flips use a brief animation, with immediate changes for reduced motion.

Full-card fronts show the title and optional quote over the illustration. Summary and tags remain stored and searchable; card type is shown on the back. Use **Hide text** to reveal the artwork beneath the front panel and **Show text** to restore it. Each displayed card remembers that choice while its view stays open, independently of other cards and DM/player views. Flips and saved revisions preserve the choice; a different card or reopened view starts visible. Hiding text does not change fit requirements.

Both card sides remain scroll-free. Backs show title/type and complete fitting text lines; an ellipsis signals continuation. **Details** opens one complete reading window when back information overflows or layout/fonts are unavailable. It contains the complete back text and retained title, type, quote, summary and tags. A complete fitting card has no Details action. Closing Details returns focus to its opener. **Open full document** remains on the front. Historical copies keep their original text.

Markdown stores this optional text in `workbench.backText` front matter; export preserves its line breaks. See the archive formats below for recovery compatibility. Write also has a separate optional **Card quote** plain-text field in the Document editor. It is saved independently of the summary and preserved through export/capture, preparation, recovery and sharing. Markdown stores it in `workbench.quote`; missing historical quotes are empty. Missing historical back text means an empty back. Older retained Markdown and hashes stay unchanged. If an old card already retained an unknown metadata key named `backText`, export reports the collision rather than overwriting that evidence; a new card can author the new field separately.

Opening a full reference saves successfully before navigating to Library. **Return to Write** or browser Back restores the originating card, tabs, panel and reference search. Cursor and scroll restoration are best effort. Save failures retain local work and guard departure.

Local artwork appears in the shared card preview. Linked sessions follow saved artwork changes. **Export to campaign** downloads reviewed Markdown for manual placement; choose **Refresh Markdown** afterward. Export inspection warns when linked card content is not reproduced by captured campaign files. AI assistance remains future work.

Writing recovery archives preserve cards and retained history through the existing recovery workspace. Markdown downloads are portable content, not a substitute for a complete Writing backup. See [historical detailed recovery instructions](history/usage-2026-10-24.md#writing-recovery) and the [accepted recovery plan](history/implementation-plan-2026-10-24.md#mw-4--portable-draft-recovery-and-release-walkthrough--accepted-plan--2026-10-20) for the full contract.

### Additional Details image

In Write's Card editor, upload one optional **Details image**, separate from **Card artwork**. JPEG, PNG and WebP files up to 10 MiB use the same validation and save safeguards. Replace it by choosing another file, or use **Remove Details image**. Failed saves retain the selection for deliberate retry; a newer local selection is not acknowledged by an older upload response.

The image appears uncropped in the existing **Details** window across Write, Library, Prepare, Play, recovery and shared cards. Distribution review asks you to open Details and load the image before confirming. It remains available to players before **Reveal back**, without hidden back text. Linked sessions follow image changes. Shared copies retain their frozen image and changing an existing shared image requires a new distribution.

Portable Writing/session ZIP archives include both image originals. Plain JSON export requires image-free content; Markdown downloads warn that the Details image is omitted. Use the portable ZIP for preservation.

## Prepare

Prepare owns ordered membership and preparation notes. Linked cards follow saved changes. Open **Add material** or **Add cards from Library** to use the unified picker; select or create a destination first when needed. New membership uses whole-card Library Add. Historical prepared sections and duplicate copies remain readable and portable.

Prepared material opens in **Read**. Valid prepared Scenes also offer **Scene planning** for explicit links to already-prepared cards. Inspect a linked card and use **Back to scene**; session notes stay selected while item notes follow the selected prepared item.

**In session** identifies an existing member. Choose **View in Prepare** to navigate to it without adding or moving it. Saving a linked card updates its content in Prepare and Play. An incomplete save stays visible with an issue message. It cannot be newly shared until the issues are resolved. Existing shared copies stay independent. Removing a member confirms affected Scene associations and removes only that session’s placement. Removing the active Scene clears its slot.

## Play

Every prepared item has exactly one runtime location: Session Cards, Pile 1, Pile 2, Used, or the reserved active Scene slot. The two piles retain names, order and displayed covers. New material enters the front of Session Cards. Used means manually set aside; it does not mean discovered by players.

Drag a movable card surface to move it; on touch screens, hold briefly before dragging. Clicking reads the card. Flip, document and card-action controls stay separate. Card menus provide keyboard move/reorder alternatives, including within Show all. The active Scene cannot be dragged. Clear search/type filters before dragging Session Cards or Used. **Show all** opens pile contents; changing the cover does not select another document or move cards. Search/type filtering applies to Session Cards and Used, while pile contents remain available.

Pile headers contain the name, rename action, card count and **Show all**. Side arrows change the displayed cover without changing pile order or the selected document. Multiple-card piles have decorative stacked edges. **Show all** opens a bounded card grid: drag to reorder, or drop on **Other pile**, **Session Cards** or **Used cards** in its header. Each card's **⋯** actions provide keyboard movement and ordering. Reordering keeps the displayed cover; moving that card away advances the cover to the next surviving card. Reading a card closes the tray; Close or Escape returns focus to Show all.

Activate or change a Scene explicitly. The Scene overview offers Keep current piles, customization and cancellation. Related cards come from Preparation's session-specific associations. Confirmation applies the Scene and selected movements together. Reading, Library inspection and cover changes never activate a Scene. Reopening and visiting Prepare preserve committed arrangement; temporary overlays, panel mode and selected document need not persist.

The right panel switches between **Notes / Document**. Document shows the saved Markdown for linked cards and retained Markdown for historical items. Inside Notes, **Live notes** starts with the new/edit composer and five recent notes; **Preparation** shows read-only Session/Selected Item references; **History** contains complete session chronology, pins, cross-session resource/Scene history and reload/recovery tools. Switching these views or Notes/Document retains unsubmitted text, edit context, captured Scene, primary resource and reader selection. Choosing Edit explicitly returns to Live notes after any unsaved-edit confirmation. Unsaved-note departure guards remain active.

Create a PlayNote with Markdown and at most one primary resource. The server captures active Scene context; changed Scene context requires explicit review with text retained. Save the note, then edit it to pin it. Pins remain in full chronology. Failed or uncertain saves retain retry identity instead of creating duplicates.

Expand **Card history across sessions** to select a prepared copy and view primary-resource or captured-Scene history. Pins and full chronology paginate independently. History retains captured titles and session provenance after original removal, uses exact origin-qualified identity, and never merges by title or path. Session links retain unsaved-draft guards.

## Share

To remove an active or inactive player, open **Players → Manage → Delete player** and confirm the deletion. This permanently deletes their personal piles and cards, including claimed Group Inventory. Pairing links stop working and paired devices lose access on their next server interaction. Cards already transferred away stay with their current owner. Choose **Deactivate** to suspend access while keeping the player's collection.

Select the campaign and prepared session in **Share**. New distribution uses the current saved card content for live session members. Open **Players** to manage the roster and pair tablets. Open **LAN settings** to enable sharing or choose the local address. You can distribute cards while LAN sharing is disabled. To permanently remove a single paired device, open **Players → Manage → Manage devices** and confirm **Delete device**. The device loses access and can pair again with a fresh invitation. On a prepared source, choose **Share**, inspect both sides and artwork, select Group Unsorted, an existing/new Group pile or one player's Unsorted, choose Handout or Inventory and confirm. Artwork must load before confirmation. Changed content requires review again. An uncertain response offers **Retry delivery**, which recovers the same copy even after closing/reopening that dialog in the same workspace. A subsequent new distribution deliberately creates another copy.

Select the Group or named player destination to inspect actual shared cards. Tablets show **Group Cards** and **My Cards** separately; personal cards are private to that player. Click/tap or keyboard-activate a card to expand, flip with its on-card control, and use complete side reading when necessary. Players never receive the full source document. Quiet arrival indicators do not navigate or interrupt reading. Transport loss retains stale reading in memory; access denial hides content. Reload requires connection. Shared copies retain their frozen text and artwork after prepared-source removal.

Drag Group Inventory onto **My Cards** (or **My Cards · Claim** inside Show all) to claim it immediately into My Cards Unsorted without leaving Group. If another player claims first, the view refreshes with an unavailable message. In My Cards, drag Inventory to **Remove · confirm**; removal is permanent, requires confirmation, and applies only to your Inventory. Handouts cannot be claimed or removed by players.

The DM drags active Inventory to Group, a Group pile or a player to transfer it. Dragging to **Remove · confirm** discards Inventory; **Withdraw · confirm** removes a Handout, both with confirmation. Removal and withdrawal are permanent for that copy. Other copies stay in their collections, and the DM can distribute a new copy from the prepared card. Unknown connection loss disables commands while retaining local reading; reconnect refreshes state before commands resume.

A prepared card with active shares shows a copy count. Open it to see recipients and each copy's status across sessions. A meaningful change to shareable content can make a copy outdated. Editing only the document body leaves the status unchanged. Shared content stays as delivered.

Use **New pile** to create an empty pile. The DM manages Group piles. Players can move and reorder Inventory and Handouts between existing Group piles and Group Unsorted, and manage their own My Cards piles across paired devices. Group movement keeps cards shared with Group; Claim is separate. The DM can inspect personal piles but cannot reorganize them. The pencil beside the pile name renames it; the **⋯** menu offers earlier/later order and deletion. Deleting a nonempty pile asks for confirmation and appends its cards to the same collection's Unsorted in pile order; empty deletion is immediate. Drag between piles and Unsorted to move cards; drop onto another card to insert before it. These moves preserve recipient and mode.

Tap a pile cover to browse its cards, then tap an individual card to expand it. The DM also has a **Show all** button; player pile headers omit it. Unsorted cards expand directly. Tap outside an expanded card or press Escape to close it; card controls and contextual actions keep it open.

Pile arrows beside the cover change the organizer's saved default cover; Group viewers browse locally. Covers survive reordering and advance when their card leaves. Counts, empty piles and **Show all** remain available; Show all opens a bounded grid with card reading and drag destinations. Moving an accessible card preserves an open reader. Shared collections are independent of Prepare and Play. Session/Writing archives do not back up Sharing state or artwork.

Drag a prepared source onto a collection destination or Group pile to open distribution review with that destination selected; mode and confirmation remain explicit. Drag active Inventory to another collection for immediate same-instance transfer; personal destinations always use Unsorted. While inspecting a player collection, Group pile destinations appear during eligible dragging. Dragging never changes Prepare or Play.

Organizers can drag an individual card from a pile cover, Unsorted or Show all to another owned location. Drop onto another card to insert before it; drop on a location target to append. On tablets, drag eligible Group Inventory onto sticky **My Cards** to claim without leaving Group. Inside Show all, use its conditional **My Cards · Claim** target. Eligible **Remove** or **Withdraw** drop targets require confirmation.

On touch screens, swipe to scroll or briefly hold a card: the card highlights and permitted destinations appear before movement. Move to drag; releasing a hold without movement cancels without opening the card or executing an action. Flip and reading controls work independently. Escape, touch cancellation or release outside a permitted target cancels. A source that disappears or changes location, navigation or connection/access loss also cancels. Sharing Card actions menus have been removed on all surfaces, including expanded readers. Close the expanded reader before dragging a card; non-drag alternatives for these card commands are no longer provided. Pile-management controls and the prepared-card Share button remain. Physical-tablet/Safari behavior and owner acceptance remain separate from automated Chromium evidence.

The sticky player header combines the collection title, Playing as identity, connection indicator and collection navigation. Identity and connection stay in place when switching collections. Long player names truncate; longer errors and command feedback remain below the header. Both DM Share and player cards show Handout/Inventory above the card at the left edge. Multi-card piles show layered card backs; their cover keeps the same size as a single-card pile.

### Sharing disclosure

In **Share card**, choose what players can see. The preview follows your choice. Cards with stats offer three options, whether you entered the stats manually or loaded them from the enemy library.

| Choice | What players see |
|---|---|
| **Front only** (default) | The front and artwork. Flipping shows the title, type and **Back not revealed**. |
| **Front and back** | The front and revealed back. Hidden stats leave no indicator. If there is no back text, the back says **No back information**. |
| **Front, back and stats** | The revealed back includes stats. Open **Details** for any overflow. |

For cards without stats, use **Reveal back immediately** to include the back. A separate Details image is always available, even with **Front only**. Check the image for information you want to keep private.

In the DM collection, the label above a card with stats shows its current player visibility. The DM can still read the complete card. Choose **Reveal back** and confirm **Reveal back now** to show the back while keeping stats hidden. Once the back is visible, choose **Reveal stats** and confirm **Reveal stats now** to show all stats. Players see the change on their next refresh or reconnect.

**Reveals are permanent for that copy**, including for future recipients. Claiming, transferring, moving, removing, restoring or restarting preserves the choice. Other copies have their own permissions. If delivery is uncertain, **Retry delivery** keeps the original choice and avoids creating a duplicate.

## Transfer and recovery

**Export session** captures the current saved content of linked cards, including incomplete edits. Independent items keep their stored content. The archive includes quotes, stats, both image originals when present, links, preparation notes, Scene associations, runtime locations, covers, names and PlayNotes. It works without the original Library or campaign files. Saved snapshots use v15. Sessions containing only compatible retained or unchanged approved content use v14. Readers accept v10 through v15.

Imports create independent sessions with new session, item and note IDs. In Prepare, open **Review Library match** on an independent whole card to inspect a same-campaign match by card ID and type. Choose **Link to Library card** and confirm to follow saved changes. The item keeps its notes and position. Deleting the linked card can then remove that item and its notes. Leaving the copy independent protects it from Library changes. Older copies with uncertain origins also require this review. A missing, conflicting or incomplete match may require attention in Write before linking.

Keep session archives and Writing recovery archives for their distinct purposes. They do not constitute a complete PostgreSQL operational backup. Session-use packaging and operational backup/restore remain [future work](future-work.md).

### Enemy library

In **Write**, expand **Create document** and choose **New NPC from enemy library**. Search by any part of a name, choose an enemy and press **Select**. The new NPC opens on the Card tab with the enemy name and editable stats. You can rename it and add your own artwork, quote, back text and document.

To give an existing NPC combat stats, expand **Stats (optional)** and choose **Load from enemy library**. Selecting an enemy changes only the stats, even if the title is empty. If the NPC already has stats, confirm replacement of the entire block or cancel to keep your edits. Write saves imported stats like other edits.

The read-only library is shared across campaigns. Each NPC keeps an independent copy. Editing one NPC leaves the library and other NPCs unchanged. The import includes mechanical rules and spell limits. Lore and source scans stay out of the card.

### Optional structured stats

In Write's Card tab, expand **Stats (optional)** and choose **Add stats**. Stats and back text are independent: use either, both or neither for any card type. Author the values directly; score modifiers, saves, HP dice and CR/level notes are not calculated. Add ordered custom sections and named entries, unnamed paragraphs or spellcasting. Use the section/entry move buttons to change their order. Removing stats asks for confirmation and preserves back text.

The back prioritizes complete core stats, then back text, supporting information and complete authored sections. Typography stays fixed; an ellipsis marks continuation into the same **Details** window used for full text and the additional image. Sharing a back keeps stats hidden unless you explicitly include or reveal them. Linked sessions follow saved stat changes. Shared copies retain their original stats.

Markdown export omits stats and warns before export. Writing recovery JSON/ZIP and portable session archives preserve stats; ZIP remains necessary when images are included. Writing JSON/ZIP formats are v11/v12, with supported earlier readers retained.
