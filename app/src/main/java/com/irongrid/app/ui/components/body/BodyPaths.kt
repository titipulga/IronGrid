package com.irongrid.app.ui.components.body

import com.irongrid.app.data.model.MuscleGroup
import com.irongrid.app.data.model.SubMuscle

/**
 * Hand-drawn anatomy in a 220 × 512 design space.
 *
 * X is the distance from the body's centre line and only the right half is defined, the left half is
 * mirrored when drawing. That keeps the figure exactly symmetric and halves the hit testing.
 * Paths use the SVG commands M, L, C and Z with absolute coordinates only.
 */
internal object BodyPaths {
    val silhouette = listOf(
        "M-1 8 C13 8 21.5 18 21.5 35 C21.5 42 21 47 20 52 C18.5 63 10 75 -1 76 Z",
        "M20.5 36 C24.5 34 26 40 24.5 46 C23.5 50.5 21.5 53 19 52 Z",
        "M44 101 C61 97 76.5 106 79 126 C80.4 138 82 150 84 163 C85.6 177 87.4 188 91 199 C96.8 213 99.6 231 99.6 249 C99.6 262 100.4 273 102 283 C106.6 291 109 303 107.4 315 C106.4 325 102.6 334 97.4 334.6 C93.4 335 92.4 329 91.8 321 C91.4 317.5 90.4 316 89 317.5 C87 319.5 83.6 317.6 83.6 313 C83.6 303 85.4 294 87 285 C84.5 267 77 244 70.5 222 C66.5 208 62 193 58 179 C54 166 51 156 49 146 L38 120 Z",
        "M-1 60 L13.5 60 C13 70 13 78 15 84 C22 94 37 97 50 101 C58 105 62 112 62 120 L52.5 148 C52.8 168 47.5 188 41.5 206 C38 217 37.5 227 40 237 C44.5 250 51 264 53.4 283 C56.6 309 53 344 44.8 370 C43 381 44 390 46.4 400 C49.6 419 45.6 444 38.6 468 C37.2 477 37 483 38.5 489 C42.5 497 47 504 45.5 509 C41 514 27 514 22.5 510 C20.5 503 23 491 23 480 C21 460 12.6 440 11.6 417 C11 402 14.6 392 14 380 C12.5 350 6 320 3 289 L-1 287 Z",
    )

    /** The ribs of the serratus: plain anatomy in the coarse view, a region of its own in the detail view. */
    private val serratus = listOf(
        "M24.4 164.6 C32 162.4 41 157.8 48.6 150.4 C49.8 154 50.2 157.5 50 161 C43 168.4 33.6 172.8 24.6 174.4 Z",
        "M24.7 177.4 C33.6 175.8 42.6 171.4 49.6 164.6 C49 169 48 173.4 46.8 177.6 C40.4 182.8 32.6 186 24.8 187 Z",
        "M24.8 190 C32.4 189 39.6 186 45.8 181.2 C45.4 182.8 45 184 44.5 185.4 C38.6 190.6 31.6 194.8 24.7 197 Z",
    )

    private val kneesAndFeet = listOf(
        "M28.5 371 C33.5 371 36.8 375 36.6 381 C36.4 387 33.4 391 29.6 391 C25.8 391 23 387 22.8 381.5 C22.6 375 24.6 371.4 28.5 371 Z",
        "M20.4 396.5 C26 393.6 34 393.6 39.6 396.5 C36.4 416 34.6 440 34.6 464 C32 467 29 467 27 464 C26.2 440 24 416 20.4 396.5 Z",
        "M25.4 492 C29 489.4 33 489.4 36 492 C39 497.6 41.8 502 42 505.4 C37 508 29.6 508 25.4 505.6 C24.4 501 24.4 496 25.4 492 Z",
    )

    val frontDetails = serratus + kneesAndFeet
    val frontDetailsFine = kneesAndFeet

    val backDetails = listOf(
        "M27 490 C30 491.4 33 491.4 35.4 490 C36.8 496 38 501 38.4 505 C34.6 507.6 29.6 507.6 26.2 505.4 C25.8 500 26 495 27 490 Z",
    )

    private val forearm = listOf(
        "M88.6 201 C94.2 214 97.4 231 97.5 249 C97.6 261 98 271 98.8 280 C96.5 282 94.5 282.5 92.8 282.5 C91.5 262 88 238 82.5 217 C82 210 84.5 205 88 201 Z",
        "M70 203 C75 207 79 211 80.5 218 C86 239 89 262 90.3 282.5 C89 282.5 88.3 282 87.6 281 C84.6 263 78 242 72.3 222 C70.6 215 69.6 209 70 203 Z",
    )

    val front: Map<MuscleGroup, List<String>> = mapOf(
        MuscleGroup.TRAPS to listOf(
            "M15.5 86.5 C22 95.5 35 98.5 46 101 C37 104 25 103.5 14.5 99.5 C13 95 13.5 90 15.5 86.5 Z",
        ),
        MuscleGroup.CHEST to listOf(
            "M2 110.5 C8 104.5 25 105.5 42.5 105.6 C46.8 113.5 50 124 51.4 134.5 C49.6 144.5 44.4 152 36.4 156.4 C26 161.6 10 161.4 2 154 Z",
        ),
        MuscleGroup.FRONT_DELT to listOf(
            "M45.5 105 C52 101.8 59.5 102.6 63.5 106.5 C66.5 119 66 134 61.5 148 C57.5 144.5 54.8 139 53.6 132 C52 122 49 112.5 45.5 105 Z",
        ),
        MuscleGroup.SIDE_DELT to listOf(
            "M66 105.6 C73 109.6 76.8 117.6 77.4 127 C78.4 137.5 79.2 147 80 156 C75.6 154.4 69 151.4 64 149.6 C68.5 136 69 120 66 105.6 Z",
        ),
        MuscleGroup.BICEPS to listOf(
            "M61.5 152 C67.6 153.4 74.6 156.8 80.4 159.6 C82.8 172 84 184 85 194.5 C81 201 73.6 201.4 69 197 C64.6 184 60 170 56.8 157.5 C58 154.5 59.5 152.8 61.5 152 Z",
        ),
        MuscleGroup.FOREARMS to forearm,
        MuscleGroup.ABS to listOf(
            "M2 160 C8 163.5 15 164 21 162.6 C21.8 168 22 174 21.8 179 C15 181.5 8 182 2 181.4 Z",
            "M2 184.4 C8 185 15 184.5 21.7 182 C21.8 189 21.6 196 21.3 202 C14.5 204 8 204.4 2 204 Z",
            "M2 207 C8 207.4 14.5 207 21.1 205 C20.8 212 20.6 219 20.7 225.6 C14 227 8 227.3 2 227 Z",
            "M2 230 C8 230.3 14.5 230 20.9 228.6 C20 246 12.5 264 2 277 Z",
            "M24.6 199.5 C31 197 37.4 192.6 43.6 187 C42 193.5 40.4 199.5 38.8 205 C35.4 216.5 35 227 37.2 236.8 C30.8 239.5 26.4 243.5 23.4 249 C24.6 232 24.8 216 24.6 199.5 Z",
        ),
        MuscleGroup.ABDUCTORS to listOf(
            "M39.6 242.6 C44.4 254.5 50 268 51.6 283 C52.2 289 52.6 295 52.7 301 C46.4 291 40.4 275 37 257 C37.3 251.5 38.2 247 39.6 242.6 Z",
        ),
        MuscleGroup.ADDUCTORS to listOf(
            "M4.8 291 C12 288 17.5 281 21.5 273 C19.5 292 19.8 309 21.4 325 C20.5 336 18.2 345 15.4 352 C11.8 331 7.4 312 4.8 291 Z",
        ),
        MuscleGroup.QUADS to listOf(
            "M34.5 261 C38.4 280 44.4 297 44.6 316 C44.6 333 40.8 349 36 363 C33.4 366 30 366 28 363 C24.6 343 21.5 318 23.2 293 C24.4 280 28.5 269 34.5 261 Z",
            "M45.6 294 C49 298.5 52 305 52.6 311 C53.4 332 49.2 351 43.4 367.5 C41.2 371.5 38.4 370 38.2 366.5 C42.8 351 46.8 333 46.8 316 C46.8 308 46.4 301 45.6 294 Z",
            "M22.2 331 C23 343 24.2 354 25.6 364.5 C25.6 371 23.4 376 19.8 376.5 C16.4 376 15.4 369 16.4 360 C18.6 351 21.2 342 22.2 331 Z",
        ),
        MuscleGroup.CALVES to listOf(
            "M16.2 394.5 C19.4 404 21.6 418 22.6 432 C23 442 23.4 452 23.8 461 C18.8 448 13.8 432 13.6 417 C13.4 409 14.8 401 16.2 394.5 Z",
            "M43 394.5 C46.8 408 46.8 424 43.6 440 C42 449 39.6 458 37.6 465 C36.4 452 36.8 438 38 424 C38.8 414 41.2 404 43 394.5 Z",
        ),
    )

    val back: Map<MuscleGroup, List<String>> = mapOf(
        MuscleGroup.TRAPS to listOf(
            "M1.8 74 C6 74 9.5 75 12.2 77 C12.4 83 14 88 18 91.5 C27 97.5 38 99.5 47 102 C41 105.5 34 109.5 29 115 C21 126 12 150 1.8 176 Z",
        ),
        MuscleGroup.REAR_DELT to listOf(
            "M33.5 114.5 C41 107 53 102 63 106 C66.5 119 66.5 134 63 148.5 C58.5 143.5 54 137 49.5 130 C45 123.5 39.5 118.5 33.5 114.5 Z",
        ),
        MuscleGroup.SIDE_DELT to listOf(
            "M65.8 106 C72.8 110 76.8 117.6 77.4 127 C78.4 137.5 79.2 147 80 156 C75.6 154.8 70 152.9 65.3 150.6 C69 136 69 121 65.8 106 Z",
        ),
        MuscleGroup.UPPER_BACK to listOf(
            "M30.5 117.5 C37.5 121 43.5 126.5 47.8 133 C49.8 136 51 139 51.4 142.5 C46.5 148.5 38 151.5 27 151 C22.5 150.8 18 150 14.6 149 C20 137 25 125.5 30.5 117.5 Z",
        ),
        MuscleGroup.LATS to listOf(
            "M13.3 152 C26 155.8 42 154.5 51 147 C51 167 46.5 186.5 41 204.5 C39.8 209 39 213 38.4 217 C32 218 26 222 21 228 C12.5 217 6 201 2.6 180 C6 171 10 161 13.3 152 Z",
        ),
        MuscleGroup.LOWER_BACK to listOf(
            "M2 190 C5 206 11 220 18.6 230.5 C17.6 238 16 244 14 250 C9.5 252 5 256 2 261 Z",
        ),
        MuscleGroup.ABDUCTORS to listOf(
            "M21.5 231 C26 225 32 221.5 38.4 220.5 C38 226 38.4 232 39.8 238 C43.5 249 49 259 50.8 272 C44 260 32 252 17 249.5 C19 243.5 20.6 237.5 21.5 231 Z",
        ),
        MuscleGroup.GLUTES to listOf(
            "M2.4 265 C6 257.5 11 253 17 252.6 C33 254.5 48.4 264 51.6 280 C53 294 45 303.5 32 305 C19 306.5 7.5 303.5 3 295 Z",
        ),
        MuscleGroup.HAMSTRINGS to listOf(
            "M30.8 308.4 C41 307.5 48.6 303 52.4 295 C54.4 317 50.8 342 44 365.5 C41.8 372.5 38 372 36.6 366 C33.4 349 31 328 30.8 308.4 Z",
            "M5.6 301.5 C11.5 306.5 19.5 308.8 27.8 308.6 C28 329 29.6 346 30 360 C28.6 371 24.5 376.5 20 376 C17 375 16.4 369 16 362 C13.4 341 8.2 321 5.6 301.5 Z",
        ),
        MuscleGroup.CALVES to listOf(
            "M30.6 390 C35.4 381.5 41.6 384 43.6 394.5 C47.6 408 47 424 42.8 438 C39 445 33.6 443 31.8 436 C30.4 421 30 405 30.6 390 Z",
            "M28 390 C24.2 381.5 17.6 383.5 16.2 394 C12.4 407 13.4 425 18.6 441 C22.2 448.5 27.6 447 29 439 C29.4 422 28.6 406 28 390 Z",
            "M22.6 451 C26.5 450.5 29.4 447.4 30.6 443 C32.6 446.6 36 447.6 39 446.4 C37.6 454 36.4 461 35.6 468 C34.4 475 33.4 481 32.8 487 C30.8 489 28.8 489 27.4 487 C26.8 474 24.6 462 22.6 451 Z",
        ),
        MuscleGroup.TRICEPS to listOf(
            "M66 153.4 C71 155.8 76 157.6 80.4 159 C82.8 171.5 84 184 86.4 195 C82.8 194 79.6 191.5 77.8 187.5 C74 176.5 70.4 165 66 153.4 Z",
            "M62.6 152 C67.5 164 71.6 177 75.4 188.8 C76.6 193.4 79.6 196.6 83 198.4 C78.6 201.6 73.4 201.4 69.8 198.4 C65.4 184.4 60 170 56.8 157 C58.4 154.4 60.4 152.8 62.6 152 Z",
        ),
        MuscleGroup.FOREARMS to forearm,
    )

    private fun front(group: MuscleGroup, vararg parts: Int) = parts.map { front.getValue(group)[it] }
    private fun back(group: MuscleGroup, vararg parts: Int) = parts.map { back.getValue(group)[it] }

    /** The subdivisions fit into the outlines of the coarse view, so switching does not move the figure. */
    val frontFine: Map<SubMuscle, List<String>> = mapOf(
        SubMuscle.UPPER_TRAP to front(MuscleGroup.TRAPS, 0),
        SubMuscle.UPPER_CHEST to listOf(
            "M2 110.5 C8 104.5 25 105.5 42.5 105.6 C45.8 111.6 48.4 119 50 126.6 C36 120.5 18 121 2 124.5 Z",
        ),
        SubMuscle.MID_CHEST to listOf(
            "M2 126.2 C18 122.8 36 122.2 50.4 128.4 C50.8 130.4 51.2 132.4 51.4 134.5 C51 137 50.3 139.4 49.4 141.6 C36 143.5 18 144.8 2 143.5 Z",
        ),
        SubMuscle.LOWER_CHEST to listOf(
            "M2 145.2 C18 146.6 35.5 145.4 48.6 143.4 C46 149 41.8 153.4 36.4 156.4 C26 161.6 10 161.4 2 154 Z",
        ),
        SubMuscle.SERRATUS to serratus,
        SubMuscle.FRONT_DELT to front(MuscleGroup.FRONT_DELT, 0),
        SubMuscle.SIDE_DELT to front(MuscleGroup.SIDE_DELT, 0),
        SubMuscle.BICEPS_SHORT to listOf(
            "M61.5 152 C64 152.6 67 153.6 69.8 154.8 C72 166 74.4 178 76 189 C74.6 193.6 72 196.6 69 197 C64.6 184 60 170 56.8 157.5 C58 154.5 59.5 152.8 61.5 152 Z",
        ),
        SubMuscle.BICEPS_LONG to listOf(
            "M71.4 155.5 C74.6 156.9 77.6 158.3 80.4 159.6 C81.9 167.4 82.9 175 83.7 182.4 C81.6 185.6 79.6 187.6 77.5 188.6 C76 177.6 73.6 166.4 71.4 155.5 Z",
        ),
        SubMuscle.BRACHIALIS to listOf(
            "M84 184.8 C84.4 188.2 84.7 191.4 85 194.5 C81.6 200.2 75.6 201.2 71 198.6 C74.6 197 77 193.8 78 190.2 C80.2 189 82.2 187.2 84 184.8 Z",
        ),
        SubMuscle.FOREARM_EXTENSORS to forearm.take(1),
        SubMuscle.FOREARM_FLEXORS to forearm.drop(1),
        SubMuscle.RECTUS_ABDOMINIS to front(MuscleGroup.ABS, 0, 1, 2, 3),
        SubMuscle.OBLIQUES to front(MuscleGroup.ABS, 4),
        SubMuscle.ABDUCTORS to front(MuscleGroup.ABDUCTORS, 0),
        SubMuscle.ADDUCTORS to front(MuscleGroup.ADDUCTORS, 0),
        SubMuscle.RECTUS_FEMORIS to front(MuscleGroup.QUADS, 0),
        SubMuscle.VASTUS_LATERALIS to front(MuscleGroup.QUADS, 1),
        SubMuscle.VASTUS_MEDIALIS to front(MuscleGroup.QUADS, 2),
        SubMuscle.CALF_INNER to front(MuscleGroup.CALVES, 0),
        SubMuscle.CALF_OUTER to front(MuscleGroup.CALVES, 1),
    )

    val backFine: Map<SubMuscle, List<String>> = mapOf(
        SubMuscle.UPPER_TRAP to listOf(
            "M1.8 74 C6 74 9.5 75 12.2 77 C12.4 83 14 88 18 91.5 C27 97.5 38 99.5 47 102 C43.6 103.9 39.8 106 36.4 108.3 C25 104.4 13 102.6 1.8 102.4 Z",
        ),
        SubMuscle.MID_TRAP to listOf(
            "M1.8 104.2 C13 104.4 24.6 106 34.8 109.5 C32.8 111 30.8 112.9 29 115 C25.4 119.9 21.8 126 18 132.6 C12.6 131 7 130.2 1.8 130 Z",
        ),
        SubMuscle.LOWER_TRAP to listOf("M1.8 131.8 C6.8 132 12 132.7 17 134.2 C12.2 145.4 7.4 160.4 1.8 176 Z"),
        SubMuscle.REAR_DELT to back(MuscleGroup.REAR_DELT, 0),
        SubMuscle.SIDE_DELT to back(MuscleGroup.SIDE_DELT, 0),
        SubMuscle.RHOMBOIDS to listOf(
            "M30.5 117.5 C37.5 121 43.3 126.2 47.5 132.6 C40.4 140.8 30.4 146.4 19.8 149.8 C18 149.6 16.2 149.3 14.6 149 C20 137 25 125.5 30.5 117.5 Z",
        ),
        SubMuscle.TERES_MAJOR to listOf(
            "M48.6 134.4 C50.1 137 51.1 139.6 51.4 142.5 C46.5 148.5 38 151.5 27 151 C25.6 150.9 24.2 150.8 22.8 150.6 C32.4 147.6 41.6 142.4 48.6 134.4 Z",
        ),
        SubMuscle.LATS to back(MuscleGroup.LATS, 0),
        SubMuscle.LOWER_BACK to back(MuscleGroup.LOWER_BACK, 0),
        // From behind the upper hip is the gluteus medius, the abductors show at the front.
        SubMuscle.GLUTE_MED to back(MuscleGroup.ABDUCTORS, 0),
        SubMuscle.GLUTE_MAX to back(MuscleGroup.GLUTES, 0),
        SubMuscle.HAMSTRINGS_OUTER to back(MuscleGroup.HAMSTRINGS, 0),
        SubMuscle.HAMSTRINGS_INNER to back(MuscleGroup.HAMSTRINGS, 1),
        SubMuscle.CALF_OUTER to back(MuscleGroup.CALVES, 0),
        SubMuscle.CALF_INNER to back(MuscleGroup.CALVES, 1),
        SubMuscle.SOLEUS to back(MuscleGroup.CALVES, 2),
        SubMuscle.TRICEPS_LATERAL to back(MuscleGroup.TRICEPS, 0),
        SubMuscle.TRICEPS_LONG to listOf(
            "M62.6 152 C67 162.8 70.6 173.4 73.6 183 C70.6 184.4 68.2 184.6 65.6 184 C62.4 174.4 59.2 166 56.8 157 C58.4 154.4 60.4 152.8 62.6 152 Z",
        ),
        SubMuscle.TRICEPS_MEDIAL to listOf(
            "M66.2 185.8 C68.8 186.3 71.4 186 74.2 184.8 C74.6 186.2 75 187.5 75.4 188.8 C76.6 193.4 79.6 196.6 83 198.4 C78.6 201.6 73.4 201.4 69.8 198.4 C68.6 194.2 67.4 190 66.2 185.8 Z",
        ),
        SubMuscle.FOREARM_EXTENSORS to forearm.take(1),
        SubMuscle.FOREARM_FLEXORS to forearm.drop(1),
    )
}
