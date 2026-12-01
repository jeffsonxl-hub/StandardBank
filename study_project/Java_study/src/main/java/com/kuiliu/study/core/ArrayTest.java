package com.kuiliu.study.core;

import java.util.Arrays;

public class ArrayTest {

    public static void main(String[] args) {
        int[] array = {12,32,2,53,35,64,72};
        //find the maximum value
        int max = array[0];
        for (int i = 1; i < array.length; i++) {
            if  (array[i] > max) {
                max = array[i];
            }
        }
        System.out.println(max);

        //insert a value 0f 50 to index 3
        int[] array2 = Arrays.copyOf(array,array.length+1);
        for (int i = array2.length-1; i > 3; i--) {
            array2[i] = array2[i-1];
        }
        array2[3] = 50;
        System.out.println(Arrays.toString(array2));

        //Sort in ascending order
        int temp;
        for  (int i = 0 ; i < array.length ; i++){
            for (int j = i ; j < array.length; j++){
                if (array[j] < array[i]){
                    temp = array[i];
                    array[i] = array[j];
                    array[j] = temp;
                }
            }
        }
        System.out.println(Arrays.toString(array));

        //Use tools of Array
        int[] array_1 = {23,43,3,53,66,32,67};
        int[] array_2 = {23,43,3,53,66,32,67};
        int[] array_3 = {24,43,38,12,26,8,67};
        int[] array_4 = {24,43,38,12,26,8,67};
        System.out.println(Arrays.equals(array_1, array_2));
        Arrays.sort(array_3);
        System.out.println(Arrays.toString(array_3));

        //find the index of a value in an array
        //二分查找法 binarySearch can only work with sorted array.
        Arrays.sort(array_4);
        int index = Arrays.binarySearch(array_4, 38);
        System.out.println(index);

//        int indx = 3;
//        int in = indx++;
//        System.out.println(in);
//        System.out.println(indx);

    }
}
