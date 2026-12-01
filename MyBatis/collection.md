```xml
<mapper namespace="com.kuiliu.springdemo.mapper.StudentMapper">  
  
    <resultMap id="studentWithCourses"  
               type="com.kuiliu.springdemo.entity.Student"  
               autoMapping="false">  
        <id property="id" column="student_id" />  
        <result property="name" column="student_name" />  
  
        <collection property="courses"  
                    ofType="com.kuiliu.springdemo.entity.Course"  
                    notNullColumn="course_id"  
                    autoMapping="false">  
            <id property="id" column="course_id" />  
            <result property="name" column="course_name" />  
        </collection>    </resultMap>  
    <select id="selectByPrimaryKey" resultMap="studentWithCourses">  
        SELECT  
            s.id as student_id,            s.name as student_name,            c.id as course_id,            c.name as course_name        FROM student s                 LEFT JOIN student_course sc  ON s.id = sc.student_id                 LEFT JOIN course c ON sc.course_id = c.id        WHERE s.id = #{id}        ORDER BY c.id    </select>
```