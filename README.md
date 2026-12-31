# RKFlipKit

[![JitPack](https://jitpack.io/v/bahaar208/RKFlipKit.svg)](https://jitpack.io/#bahaar208/RKFlipKit) · [Release 1.0.0](https://github.com/bahaar208/RKFlipKit/releases/tag/1.0.0) · [Download AAR](https://github.com/bahaar208/RKFlipKit/releases/download/1.0.0/rkflipkit-release.aar)

Flip between two Android views with `card.flip()`. Show a question and its answer, turn a photo over to reveal its details, or switch between a summary and an interactive list. Both sides stay in memory. A checked box stays checked, and a list keeps its scroll position when you flip back.

**Android 5.0+ (API 21)** · **Java and Kotlin** · **12 animation styles** · **No runtime dependencies** · [MIT](LICENSE)

[Short demo](#short-demo) · [Full demo](#full-demo) · [Install](#getting-started--installation) · [Quick start](#quick-start) · [Styles](#animation-styles) · [Touch](#touch-and-interactive-controls) · [Examples](#images-and-layouts) · [RecyclerView](#recyclerview) · [Auto flip](#auto-flip) · [Callbacks](#state-and-callbacks) · [API](#api-reference)

## Short demo

Watch the same card flip between day and night with **Page turn**, **Cube**, **3D** and **Deck** in a 7-second loop.

<p align="center">
  <img src="docs/rkflipkit-short.gif" width="294" alt="The developer card turns like a page, rotates like a cube, flips in 3D and fans out like a deck.">
</p>

<p align="center">
  <a href="#full-demo">Compare all 12 styles in the full demo ↓</a>
</p>

## Try the sample

Open the project in Android Studio with **JDK 17** and **Android SDK Platform 35**. Sync Gradle, select the `sample` configuration and run it on an emulator or device running API 21 or later.

The sample starts with a horizontal **Page turn** set to **750 ms**. Tap **Flip card** twice before the turn finishes to see it reverse. Then try all 12 styles, switch between horizontal and vertical motion, or adjust the duration from 200 to 1,500 ms. **Auto flip** waits 2.4 seconds between turns.

The [sample layout](sample/src/main/res/layout/activity_main.xml) uses two ordinary `ImageView` children. [MainActivity](sample/src/main/java/rk/bahaar208/rkflipkit/sample/MainActivity.java) splits the [day and night illustration](sample/src/main/res/drawable-nodpi/developer_studio.png) into two images when the screen opens. You can supply separate drawables in your own app.

## Getting Started / Installation

RKFlipKit requires Android 5.0 or later (`minSdk` 21). To install it through JitPack, follow both steps below. At each step, use **one** example matching the file you’re editing. Both Groovy and Kotlin DSL work with Java and Kotlin apps.

### 1. Add JitPack Repository

Open the settings file at the project root. If `dependencyResolutionManagement` already exists, add only the `maven { ... }` block inside its `repositories` section. Keep your existing repositories and repository mode. The `content` filter limits JitPack lookups to the `com.github.bahaar208` group.

**For Groovy (`settings.gradle`)**

```groovy
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        maven {
            url 'https://jitpack.io'
            content { includeGroup('com.github.bahaar208') }
        }
    }
}
```

**For Kotlin DSL (`settings.gradle.kts`)**

```kotlin
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        maven {
            url = uri("https://jitpack.io")
            content { includeGroup("com.github.bahaar208") }
        }
    }
}
```

### 2. Add Library Dependency

Open the **`:app` module** build file. If it already has a `dependencies` block, add just the `implementation` line.

**For Groovy (`app/build.gradle`)**

```groovy
dependencies {
    implementation 'com.github.bahaar208:RKFlipKit:1.0.0'
}
```

**For Kotlin DSL (`app/build.gradle.kts`)**

```kotlin
dependencies {
    implementation("com.github.bahaar208:RKFlipKit:1.0.0")
}
```

Click **Sync Now** in Android Studio. Once Gradle finishes, follow the [quick start](#quick-start) to create your first flip.

### Other installation methods

If you installed RKFlipKit through JitPack, skip this section. Otherwise, choose one of the following options.

#### Local AAR

[Download rkflipkit-release.aar](https://github.com/bahaar208/RKFlipKit/releases/download/1.0.0/rkflipkit-release.aar) from the 1.0.0 release. Copy it to **`app/libs/`** in your app. Create the `libs` folder alongside the app module's `src` folder if it is missing.

To build the AAR from source, run `.\gradlew.bat :rkflipkit:assembleRelease` in Windows PowerShell or `./gradlew :rkflipkit:assembleRelease` on macOS or Linux from the repository root. The file appears at `rkflipkit/build/outputs/aar/rkflipkit-release.aar`.

Add this dependency to `app/build.gradle.kts` or `app/build.gradle`. The same syntax works in both.

```kotlin
dependencies {
    implementation(files("libs/rkflipkit-release.aar"))
}
```

#### Project module

If the app and library share a Gradle project, add `include(":rkflipkit")` to the project's settings file and add the dependency below to the app module. This is how the [sample app](sample/build.gradle) uses the library.

```kotlin
dependencies {
    implementation(project(":rkflipkit"))
}
```

## Quick start

`RKFlipView` extends `FrameLayout`. Give it **exactly two direct children**. The first is the front and the second is the back. Either child can contain a whole layout. Place the **Flip** button outside the container so it stays available during the animation.

### 1. Create the layout

Save this as `res/layout/activity_main.xml`. This example works without any image resources.

```xml
<LinearLayout xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:app="http://schemas.android.com/apk/res-auto"
    android:layout_width="match_parent"
    android:layout_height="match_parent"
    android:gravity="center"
    android:orientation="vertical"
    android:padding="24dp">

    <rk.bahaar208.rkflipkit.RKFlipView
        android:id="@+id/card"
        android:layout_width="match_parent"
        android:layout_height="200dp"
        app:flipStyle="page_turn"
        app:flipDirection="horizontal"
        app:flipDuration="750"
        app:flipOnTouch="true">

        <TextView
            android:layout_width="match_parent"
            android:layout_height="match_parent"
            android:background="#FFF1D6"
            android:gravity="center"
            android:padding="16dp"
            android:text="How many bits are in a byte?"
            android:textColor="#142E35"
            android:textSize="22sp" />

        <TextView
            android:layout_width="match_parent"
            android:layout_height="match_parent"
            android:background="#123444"
            android:gravity="center"
            android:text="8 bits"
            android:textColor="#FFFFFF"
            android:textSize="32sp" />
    </rk.bahaar208.rkflipkit.RKFlipView>

    <Button
        android:id="@+id/flip"
        android:layout_width="wrap_content"
        android:layout_height="wrap_content"
        android:layout_marginTop="16dp"
        android:text="Flip card" />
</LinearLayout>
```

### 2. Connect the button

Choose one example for your activity. Keep your app's package declaration above the imports.

**Java**

```java
import android.app.Activity;
import android.os.Bundle;
import rk.bahaar208.rkflipkit.RKFlipView;

public class MainActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        RKFlipView card = findViewById(R.id.card);
        findViewById(R.id.flip).setOnClickListener(v -> card.flip());
    }
}
```

**Kotlin**

```kotlin
import android.app.Activity
import android.os.Bundle
import android.widget.Button
import rk.bahaar208.rkflipkit.RKFlipView

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val card = findViewById<RKFlipView>(R.id.card)
        findViewById<Button>(R.id.flip).setOnClickListener { card.flip() }
    }
}
```

### 3. Try the controls

Tap the center. The question stays in place. Tap the left or right edge to reveal the answer. Press **Flip card** during a turn to reverse it from its current position.

## Animation styles

Set `app:flipStyle` in XML or call `setFlipStyle()` on the UI thread. Changing the style selects the effect. Call `flip()` to see it.

```java
card.setFlipStyle(RKFlipView.FlipStyle.CUBE);
card.setFlipDirection(RKFlipView.FlipDirection.VERTICAL);
card.setFlipDuration(600);
card.flip();
```

| Style | XML value | `RKFlipView.FlipStyle` | What you see |
| --- | --- | --- | --- |
| 2D | `flip_2d` | `FLIP_2D` | The front narrows to a thin line in the center. The back expands from the same line. |
| 3D | `flip_3d` | `FLIP_3D` | The card turns around its center. One edge recedes in perspective as the other comes forward. |
| Zoom | `zoom_3d` | `ZOOM_3D` | The 3D turn shrinks the whole card near the midpoint, then brings it back to full size. |
| Hinge | `hinge` | `HINGE` | One edge stays fixed while the opposite edge swings toward it and reopens. |
| Spin | `spin` | `SPIN` | The front rotates and shrinks toward the center. The back spins out to full size. |
| Slide | `slide` | `SLIDE` | Both sides travel together. One slides out as the other slides in. |
| Cube | `cube` | `CUBE` | The two sides meet along a moving edge like adjacent faces of a rotating cube. |
| Reveal | `reveal` | `REVEAL` | A straight boundary sweeps across two stationary views. Useful for comparing aligned images. |
| Page turn | `page_turn` | `PAGE_TURN` | A corner lifts and curls across the view, with a shaded paper underside and a moving shadow. |
| Blinds | `blinds` | `BLINDS` | Up to seven strips open in sequence to expose the back. |
| Iris | `iris` | `IRIS` | A circular opening expands from a point near one edge until it covers the card. |
| Deck | `deck` | `DECK` | The two sides fan apart, tilt in opposite directions and trade places like playing cards. |

### Full demo

The 86-second loop follows the table from **2D** to **Deck**. Each style flips horizontally and vertically at **400 ms**, then repeats both directions at **1,200 ms**. The last part shows edge taps, the Reverse switch, a second tap on **Flip card** to reverse a turn and Auto flip.

<p align="center">
  <img src="docs/rkflipkit-demo.gif" width="294" alt="The sample cycles through all 48 style, direction and speed combinations. A progress bar tracks the style, and the controls highlight each setting.">
</p>

<p align="center">
  <a href="#short-demo">Back to the short demo ↑</a> · <a href="docs/rkflipkit-styles.mp4?raw=true">Download the 12-style overview (MP4, 22 seconds)</a>
</p>

### Direction and reverse

| Direction | Motion for a front-to-back Slide | Active tap edges |
| --- | --- | --- |
| `HORIZONTAL` | The front moves left and the back enters from the right. | Left and right |
| `VERTICAL` | The front moves up and the back enters from below. | Top and bottom |

- **Mirror the effect** with `card.setFlipReverse(true)`. For example, a horizontal Slide now enters from the left, and a horizontal Hinge pivots on the right. Text stays readable. The symmetric 2D effect looks the same in reverse.
- **Change the destination** by calling `card.flip()` again while a turn is running. The animation retraces its path from the current position. The front and back keep their original roles.
- **Choose a specific side** with `card.showFront()` or `card.showBack()`. Repeating a request for the current target leaves the animation alone.

### Timing

`card.setFlipDuration(500)` sets a full turn to 500 ms. The animation eases in and out. A positive change applies to the next full turn. Setting the duration to `0` finishes any active turn and makes subsequent switches instant. Negative durations throw `IllegalArgumentException`.

To skip just one animation, use `card.setFlipped(true, false)` for the back or `card.setFlipped(false, false)` for the front. To finish a running turn immediately and keep the configured duration, call `card.finishFlip()`.

## Touch and interactive controls

Edge taps are off by default. Enable them with `app:flipOnTouch="true"` or `card.setFlipOnTouch(true)`. A tap on either active edge toggles the destination. The selected direction determines which edges respond.

Each edge zone is **20 dp** wide, capped at one quarter of the width for horizontal flips or one quarter of the height for vertical flips. This leaves at least the middle half available for content.

| User action | What happens |
| --- | --- |
| Tap the center | The child under the tap can respond. The built-in edge gesture does nothing. |
| Tap an empty active edge | The card flips when the finger lifts on the same edge. |
| Tap a button, checkbox, radio button or clickable row at an edge | The child gets the first chance to handle the tap. If it consumes the gesture, the card stays put. |
| Drag away from the edge, exceed Android's tap tolerance or add another finger | The pending edge flip is canceled. |
| Hold a control while a flip starts | The old press is canceled. Lifting the finger after the turn cannot activate the new side. |
| Tap anywhere inside the card during a turn | The card consumes the touch. A fresh tap works on the visible side once the turn ends. |
| Press a separate Flip button during a turn | The button stays enabled. Calling `flip()` reverses the current turn. |

**If controls cover both edges**, keep an external button like the one in the quick start. It also gives keyboard and screen reader users a labeled way to flip. You can turn off edge taps without changing the button or the input protection during animation.

## Images and layouts

To make a photo card, replace the two `TextView` children in the quick start with these two views. Supply your own `photo_front` and `photo_back` drawables and describe each image for screen readers.

```xml
<ImageView
    android:layout_width="match_parent"
    android:layout_height="match_parent"
    android:contentDescription="Studio in daylight"
    android:scaleType="centerCrop"
    android:src="@drawable/photo_front" />

<ImageView
    android:layout_width="match_parent"
    android:layout_height="match_parent"
    android:contentDescription="Studio at night"
    android:scaleType="centerCrop"
    android:src="@drawable/photo_back" />
```

For a form, replace just the second child with a layout. This example puts a checkbox along the start edge so you can test tap priority.

```xml
<LinearLayout
    android:layout_width="match_parent"
    android:layout_height="match_parent"
    android:background="#FFF1D6"
    android:gravity="center_vertical"
    android:orientation="vertical">

    <CheckBox
        android:id="@+id/review_later"
        android:layout_width="wrap_content"
        android:layout_height="wrap_content"
        android:text="Review this card later"
        android:textColor="#142E35" />
</LinearLayout>
```

Check the box, flip to the front, then return. The same checkbox is still checked. RKFlipView handles input at the container level, so it preserves each child's enabled state. A disabled control stays disabled.

## RecyclerView

### Show a list on one side

Use a `RecyclerView` as either direct child. For example, keep the question on the front and replace the back with the list below. Give the card a bounded height, add AndroidX RecyclerView to your app if needed, and set a layout manager and adapter as usual.

```xml
<androidx.recyclerview.widget.RecyclerView
    android:id="@+id/answers"
    android:layout_width="match_parent"
    android:layout_height="match_parent" />
```

```java
RecyclerView answers = findViewById(R.id.answers);
answers.setLayoutManager(new LinearLayoutManager(this));
answers.setAdapter(answerAdapter);
```

Import `RecyclerView` and `LinearLayoutManager` from `androidx.recyclerview.widget`. Here `answerAdapter` is your app's adapter. The list can handle scrolling and row taps, including taps at the edges. Use the external Flip button to return to the question.

### Flip individual rows

When every row contains its own `RKFlipView`, store the side with the item. RecyclerView can reuse one view holder for many items. Bind the new side immediately so a reused holder never shows the previous item's animation.

The following method belongs in a view holder with a `card` field. The example model has a mutable `boolean showingBack` field.

```java
void bind(Flashcard item) {
    card.setOnFlipListener(null);
    card.setFlipped(item.showingBack, false);
    card.setOnFlipListener((view, showingBack) -> item.showingBack = showingBack);
}
```

Clear the old listener first because an instant side change can trigger it. Bind the front and back content from the same item. If your adapter uses immutable items, store the side by stable item ID and read it on each bind.

## Auto flip

Set `app:flipAutoInterval="3000"` in XML or call `card.startAutoFlip(3000L)`. The interval is the time the card rests **between** turns. With a 3,000 ms interval and a 500 ms animation, the next turn starts about 3.5 seconds after the previous one began.

- Calling `startAutoFlip()` with a new positive interval replaces the previous timer. Passing zero or a negative value throws `IllegalArgumentException`.
- A handled touch pauses the countdown. After release or cancellation, the card waits a full interval again. If a turn starts, the countdown begins when it finishes.
- The timer waits while the view is hidden or detached. It resumes when the view is attached and shown in a visible window with both children present.
- `card.stopAutoFlip()` cancels future turns. An active turn can finish normally. Use `finishFlip()` as well to end it immediately.
- `card.isAutoFlipping()` reports whether automatic flipping is enabled, including while the timer is paused.

If playback should stop whenever the activity pauses, follow the [sample activity](sample/src/main/java/rk/bahaar208/rkflipkit/sample/MainActivity.java). It stops the timer in `onPause()` and restarts it in `onResume()` only when the user has enabled Auto flip.

## State and callbacks

Use the target to decide where the card is going and the progress to see how far it has turned.

| Method | Meaning |
| --- | --- |
| `isFlipped()` | The **target** side. It becomes `true` as soon as the back is selected, even before the back appears. |
| `isFlipping()` | Whether an animation is running. |
| `getFlipProgress()` | The current position, from `0f` at the front to `1f` at the back. It decreases on the way back to the front. |

Use `setOnFlipListener` when the final side matters. Use `setOnFlipStateChangeListener` when you need to track motion, including a turn that reverses and lands where it started.

```java
card.setOnFlipListener((view, showingBack) -> {
    String side = showingBack ? "Back" : "Front";
    android.util.Log.d("RKFlipKit", side + " is now visible");
});

card.setOnFlipStateChangeListener((view, running) -> {
    android.util.Log.d("RKFlipKit", running ? "Flip started" : "Flip finished");
});
```

| Starting on the front | Motion callback (`running`) | Side callback (`showingBack`) |
| --- | --- | --- |
| Animate to the back | `true`, then `false` | `true` once the turn finishes |
| Start a turn, then reverse back to the front | `true`, then `false` | No change |
| Instantly select the back while idle | No animation | `true` immediately |
| Request the front while already there | No animation | No change |

Each setter replaces the previous listener of that type. Pass `null` to clear it.

### Rotation and visibility

Give the card a unique `android:id` so Android can save its state. If Android recreates the screen mid-turn, RKFlipView restores the **target side** immediately, without replaying the animation or sending a side-change callback. Save any runtime choices such as style, direction and autoplay in your own screen state.

When the card or its window becomes hidden, or the card detaches, a running flip finishes at its target. A request made before the view is laid out or shown also switches sides immediately. On API 26 and later the view checks whether Android has disabled animators.

### Rendering and accessibility

Both sides stay measured. At rest the hidden side is `INVISIBLE`, which keeps its space in the layout. Let RKFlipView manage the visibility of its two direct children. With `wrap_content`, the larger side can determine the card's size.

The renderer transforms and clips the live views on the canvas. It preserves child rotation, scale and alpha. To reduce work during the first turn, RKFlipView can prepare a temporary hardware layer for the incoming side. It skips this step for views larger than 1,048,576 pixels or views that already have a layer. It releases its own layer when the turn ends. Load large images before calling `flip()`.

During a turn, the card temporarily hides its descendants from accessibility services and blocks activation keys such as Enter, Space and D-pad center. It restores the previous accessibility setting when the turn ends. Give each image a useful description and keep a labeled control outside the card.

## API reference

Use the `app` namespace `http://schemas.android.com/apk/res-auto` on the root element. The defaults below apply when you omit the attributes. The sample overrides several of them.

### XML attributes and Java accessors

| XML attribute | Default | Controls | Java methods |
| --- | --- | --- | --- |
| `app:flipStyle` | `flip_2d` | One of the [12 effects](#animation-styles) | `setFlipStyle(FlipStyle)`, `getFlipStyle()` |
| `app:flipDirection` | `horizontal` | `horizontal` or `vertical` motion and tap edges | `setFlipDirection(FlipDirection)`, `getFlipDirection()` |
| `app:flipDuration` | `500` | Full turn duration in milliseconds | `setFlipDuration(int)`, `getFlipDuration()` |
| `app:flipOnTouch` | `false` | Flip on edge taps that children leave unhandled | `setFlipOnTouch(boolean)`, `isFlipOnTouch()` |
| `app:flipReverse` | `false` | Mirror the motion | `setFlipReverse(boolean)`, `isFlipReverse()` |
| `app:flipShowBack` | `false` | Start on the back when `true` | `setFlipped(true, false)`, `isFlipped()` |
| `app:flipAutoInterval` | `0` | Rest time in milliseconds. Zero disables autoplay in XML. | `startAutoFlip(long)`, `stopAutoFlip()`, `isAutoFlipping()` |

### Commands and listeners

Call the view's methods on the Android UI thread. Both enums and both listener interfaces are nested inside [`RKFlipView`](rkflipkit/src/main/java/rk/bahaar208/rkflipkit/RKFlipView.java).

| Method | Purpose |
| --- | --- |
| `flip()` | Toggle the target, even during a turn. |
| `showFront()` / `showBack()` | Turn toward a specific side. |
| `setFlipped(boolean showBack, boolean animate)` | Select a side and choose whether to animate. |
| `finishFlip()` | Complete an active turn immediately. Does nothing while idle. |
| `isFlipping()` | Check whether the card is moving. |
| `getFlipProgress()` | Read the current position between front and back. |
| `setOnFlipListener(OnFlipListener)` | Receive `onFlipped(view, showingBack)` when the settled side changes. |
| `setOnFlipStateChangeListener(OnFlipStateChangeListener)` | Receive `onFlipStateChanged(view, running)` when motion starts or ends. |

### Creating a card in Java

You can also build the view without a layout file. In an activity, create two views or inflate two layouts, then add them in front-to-back order. This example starts on the back.

```java
RKFlipView card = new RKFlipView(this);
card.addView(frontView);
card.addView(backView);
card.setFlipStyle(RKFlipView.FlipStyle.FLIP_3D);
card.setFlipOnTouch(true);
card.setFlipped(true, false);
container.addView(card);
```

Here `frontView` and `backView` are unattached views and `container` is the layout that will hold the card. Give the card a stable ID if you want Android to restore its side.

## Troubleshooting

| Symptom | What to check |
| --- | --- |
| The layout fails to inflate | Use the full class name `rk.bahaar208.rkflipkit.RKFlipView` and exactly two direct children. Wrap multiple controls for one side in a layout. |
| Edge taps do nothing | Check `flipOnTouch`, the selected direction and whether a child consumes the gesture. An external button works even with full-width rows. |
| The first call changes sides instantly | Check that the card is attached, visible and laid out. Check the duration and Android's animator settings. Use `flipShowBack` to choose the initial side. |
| A recycled row displays the wrong side | Restore the item's state with `setFlipped(savedSide, false)` on every bind. |
| Gradle cannot find a JitPack version | Check the exact tag and its build status. For a local AAR, check that the filename matches the one in `app/libs`. |

## Build and test

Run the same tasks as [Android checks](.github/workflows/android.yml) from the repository root.

```sh
./gradlew :rkflipkit:testDebugUnitTest :sample:testDebugUnitTest :rkflipkit:lintDebug :rkflipkit:assembleRelease :sample:lintDebug :sample:assembleDebug
```

In Windows PowerShell, replace `./gradlew` with `.\gradlew.bat`. The [library tests](rkflipkit/src/test/java/rk/bahaar208/rkflipkit) cover rendering, input handling, reversal, autoplay and state restoration. The [sample tests](sample/src/test/java/rk/bahaar208/rkflipkit/sample/MainActivityTest.java) exercise the demo controls.

| Output | Location |
| --- | --- |
| Library AAR for Android projects | `rkflipkit/build/outputs/aar/rkflipkit-release.aar` |
| Sample APK for devices and emulators | `sample/build/outputs/apk/debug/sample-debug.apk` |

## License

RKFlipKit is available under the [MIT License](LICENSE). Keep the copyright and permission notice when redistributing copies or substantial portions of the library.

Copyright © 2026 [Rahamtullah Momand (RK- Bahaar)](https://github.com/bahaar208)

The bundled Gradle Wrapper has its own [Apache License 2.0](gradle/wrapper/LICENSE-APACHE-2.0.txt).
